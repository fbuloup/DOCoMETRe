/*******************************************************************************
 * Copyright or © or Copr. Institut des Sciences du Mouvement 
 * (CNRS & Aix Marseille Université)
 * 
 * The DOCoMETER Software must be used with a real time data acquisition 
 * system marketed by ADwin (ADwin Pro and Gold, I and II) or an Arduino 
 * Uno. This software, created within the Institute of Movement Sciences, 
 * has been developed to facilitate their use by a "neophyte" public in the 
 * fields of industrial computing and electronics.  Students, researchers or 
 * engineers can configure this acquisition system in the best possible 
 * conditions so that it best meets their experimental needs. 
 * 
 * This software is governed by the CeCILL-B license under French law and
 * abiding by the rules of distribution of free software.  You can  use, 
 * modify and/ or redistribute the software under the terms of the CeCILL-B
 * license as circulated by CEA, CNRS and INRIA at the following URL
 * "http://www.cecill.info". 
 * 
 * As a counterpart to the access to the source code and  rights to copy,
 * modify and redistribute granted by the license, users are provided only
 * with a limited warranty  and the software's author,  the holder of the
 * economic rights,  and the successive licensors  have only  limited
 * liability. 
 * 
 * In this respect, the user's attention is drawn to the risks associated
 * with loading,  using,  modifying and/or developing or reproducing the
 * software by the user in light of its specific status of free software,
 * that may mean  that it is complicated to manipulate,  and  that  also
 * therefore means  that it is reserved for developers  and  experienced
 * professionals having in-depth computer knowledge. Users are therefore
 * encouraged to load and test the software's suitability as regards their
 * requirements in conditions enabling the security of their systems and/or 
 * data to be ensured and,  more generally, to use and operate it in the 
 * same conditions as regards security. 
 * 
 * The fact that you are presently reading this means that you have had
 * knowledge of the CeCILL-B license and that you accept its terms.
 * 
 * Contributors:
 *  - Frank Buloup - frank.buloup@univ-amu.fr - initial API and implementation [25/03/2020]
 ******************************************************************************/
package fr.univamu.ism.docometre.dacqsystems;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.eclipse.core.resources.IContainer;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.window.Window;
import org.eclipse.osgi.util.NLS;
import org.eclipse.ui.IViewPart;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PlatformUI;

import fr.univamu.ism.docometre.Activator;
import fr.univamu.ism.docometre.ApplicationActionBarAdvisor;
import fr.univamu.ism.docometre.DocometreMessages;
import fr.univamu.ism.docometre.ObjectsController;
import fr.univamu.ism.docometre.ResourceProperties;
import fr.univamu.ism.docometre.ResourceType;
import fr.univamu.ism.docometre.SessionsOrder;
import fr.univamu.ism.docometre.TrialNames;
import fr.univamu.ism.docometre.TrialStartMode;
import fr.univamu.ism.docometre.TrialValidateMode;
import fr.univamu.ism.docometre.dacqsystems.arduinouno.ArduinoUnoProcess;
import fr.univamu.ism.docometre.dacqsystems.charts.UIRefreshScheduler;
import fr.univamu.ism.docometre.dialogs.NextTrialDialog;
import fr.univamu.ism.docometre.dialogs.ValidateTrialDialog;
import fr.univamu.ism.docometre.handlers.RunStopHandler;
import fr.univamu.ism.docometre.preferences.GeneralPreferenceConstants;
import fr.univamu.ism.docometre.views.ExperimentsView;
import fr.univamu.ism.docometre.views.RealTimeChartsView;

public class ExperimentScheduler {

	public static String dataFilePathNameSeparator = ".";
	public static String dataFilePathNameSeparator_RegExpSplitter = "\\.";
	
	// Period of the stop request check while waiting for the end of the real time loop job
	private static final long STOP_CHECK_PERIOD_MS = 20;
	// Period between two calls to Process.stop() if the process is still running
	private static final long STOP_RETRY_PERIOD_MS = 1000;
	
	// Accessed from several threads (UI, scheduler and process jobs)
	private volatile RunProcessJob runProcessJob;
	
	private IResource selectedResource;
	private IResource currentSession;
	private IResource currentTrial;
	private  boolean runProcess;
	private volatile boolean running;
	
	// Run of a subject : its sessions to run, in the order they are run (see SessionsOrder.getSessionsToRun()),
	// and index of the current session in this list
	private boolean runSubject;
	private List<IFolder> sessionsToRun = new ArrayList<>();
	private int currentSessionIndex = -1;
	
	/*
	 * Process of the last trial and its DACQ configuration, kept in memory from a trial to the next one
	 * as long as the same process is executed, and released when another process is executed or at the
	 * end of the run (see acquireProcess() and releaseKeptProcess()). Without them, when no editor keeps
	 * these objects, the last handles were removed at the end of each trial : the process and its DACQ
	 * configuration were deserialized again for the next trial, and the real-time charts were created
	 * again (about 20 ms) instead of being cleared, since their DACQ configuration was a new object.
	 * Used by the scheduler job and the process jobs, one after the other (joined).
	 */
	private IResource keptProcessFile;
	private Process keptProcess;
	private DACQConfiguration keptDACQConfiguration;
	// Deserialized by the scheduler : the handle added to its DACQ configuration by Process.getDACQConfiguration() must also be removed
	private boolean keptProcessDeserialized;
	
	/*
	 * Process to execute for a trial : the kept one if it is the same, otherwise the one in memory (an editor
	 * may keep it) or a deserialized one. The scheduler adds its own handles on the process and its DACQ
	 * configuration (an editor closed during the run must not make them forgotten). The new process is
	 * acquired BEFORE the previous one is released : if both use the same DACQ configuration, it stays in
	 * memory (same object, the real-time charts are only cleared).
	 */
	private Process acquireProcess(IResource processFile) {
		Object object = ResourceProperties.getObjectSessionProperty(processFile);
		// Same process, still the object in memory for this file (it is forgotten if its file is replaced)
		if(keptProcess != null && processFile.equals(keptProcessFile) && object == keptProcess) return keptProcess;
		boolean deserialized = false;
		if(object == null) {
			object = ObjectsController.deserialize((IFile) processFile);
			ResourceProperties.setObjectSessionProperty(processFile, object);
			deserialized = true;
		}
		ObjectsController.addHandle(object);
		Process process = (Process) object;
		DACQConfiguration dacqConfiguration = process.getDACQConfiguration();
		if(dacqConfiguration != null) ObjectsController.addHandle(dacqConfiguration);
		releaseKeptProcess();
		keptProcessFile = processFile;
		keptProcess = process;
		keptDACQConfiguration = dacqConfiguration;
		keptProcessDeserialized = deserialized;
		return process;
	}
	
	/*
	 * Removes the handles of the scheduler on the kept process and its DACQ configuration : they are
	 * forgotten if nothing else (an editor for example) keeps them.
	 */
	private void releaseKeptProcess() {
		if(keptProcess == null) return;
		try {
			if(keptDACQConfiguration != null) ObjectsController.removeHandle(keptDACQConfiguration);
			if(keptProcessDeserialized) {
				DACQConfiguration dacqConfiguration = keptProcess.getDACQConfiguration();
				if(dacqConfiguration != null) ObjectsController.removeHandle(dacqConfiguration);
			}
			ObjectsController.removeHandle(keptProcess);
		} finally {
			keptProcessFile = null;
			keptProcess = null;
			keptDACQConfiguration = null;
			keptProcessDeserialized = false;
		}
	}
	
	private class RunProcessJob extends Job {
		
		private IResource processFile;
		private IResource trial;
		private Process process;
		// Set by the UI thread, read by this job : volatile so that the request is seen
		private volatile boolean stop;

		public RunProcessJob(IResource processFile, IResource trial) {
			super("Scheduling : " + processFile.getName());
			this.processFile = processFile;
			this.trial = trial;
		}
		
		@Override
		protected IStatus run(IProgressMonitor monitor) {
			IStatus returnStatus = Status.OK_STATUS;
			// Kept from the previous trial if it is the same process, released at the end of the run
			Process previousProcess = keptProcess;
			process = acquireProcess(processFile);
			int priority = Thread.currentThread().getPriority();
			TrialTimings.step(process == previousProcess ? "RunProcessJob started (process kept)" : "RunProcessJob started (process loaded)");
			try {
				process.preExecute((trial==null)?processFile:trial);
				TrialTimings.step("Process.preExecute()");
				PlatformUI.getWorkbench().getDisplay().syncExec(new Runnable() {
					@Override
					public void run() {
						TrialTimings.step("UI thread available (syncExec wait)");
						RealTimeChartsView realTimeChartsView = (RealTimeChartsView)PlatformUI.getWorkbench().getActiveWorkbenchWindow().getActivePage().findView(RealTimeChartsView.ID);
						if(realTimeChartsView != null) realTimeChartsView.updateCharts(process);
					}
				});
				TrialTimings.step("RealTimeChartsView.updateCharts()");
				
				// Manage suffix data files names
				String prefix = "";
				String suffix = "";
				if(currentSession != null && currentTrial != null) {
					prefix = ResourceProperties.getDataFilesNamesPrefix(currentSession);
					if(prefix == null) prefix= "";
					else prefix = prefix + dataFilePathNameSeparator;
					if(ResourceProperties.useSessionNameInDataFilesNamesAsFirstSuffix(currentSession)) suffix = dataFilePathNameSeparator + currentSession.getName();
					if(ResourceProperties.useTrialNumberInDataFilesNamesAsSecondSuffix(currentSession)) suffix = suffix  + dataFilePathNameSeparator + "T" + TrialNames.getNumber(currentTrial);
				}
				
				Thread.currentThread().setPriority(Thread.NORM_PRIORITY + 1);
				
				Job realTimeLoopJob = process.execute(prefix, suffix);
				realTimeLoopJob.schedule();
				// Wait for the end of the real time loop job without busy wait (a busy wait
				// would use a whole CPU core during the trial, in competition with the real
				// time loop and UI threads). The stop request is checked periodically. The
				// process is asked to stop once, and again only if it is still running
				// STOP_RETRY_PERIOD_MS later.
				long lastStopCallNanos = -1;
				while(!realTimeLoopJob.join(STOP_CHECK_PERIOD_MS, null)) {
					if(stop && (lastStopCallNanos < 0 || System.nanoTime() - lastStopCallNanos > STOP_RETRY_PERIOD_MS*1000000L)) {
						returnStatus = new Status(IStatus.CANCEL, Activator.PLUGIN_ID, null);
						process.stop();
						lastStopCallNanos = System.nanoTime();
					}
//					if(monitor.isCanceled()) { CANNOT CANCEL THIS JOB - ONLY Real time Job can be canceled
//						stop = true;
//						monitor.setCanceled(false);
//					}
				}
				TrialTimings.step("RealTimeLoopJob finished");
				// Last samples of the trial given at once to the real-time charts : they are
				// displayed before the charts are created again for the next trial
				UIRefreshScheduler.flushAll();
				TrialTimings.step("Real-time charts : last samples displayed");
//				Thread.currentThread().setPriority(priority);
//				process.postExecute((trial==null)?processFile:trial);
//				process.refreshLogFile((trial==null)?processFile:trial);
				
			} catch (Exception e) {
				e.printStackTrace();
				running = false;
				return new Status(IStatus.ERROR, Activator.PLUGIN_ID, Activator.getLogErrorMessageWithCause(e));
			} finally {
				try {
					process.postExecute((trial==null)?processFile:trial);
					TrialTimings.step("Process.postExecute() (files, diary, markers)");
				} catch (Exception e) {
					Activator.logErrorMessageWithCause(e);
					e.printStackTrace();
				} finally {
					// The handles on the process and its DACQ configuration are kept for the next trial
					Thread.currentThread().setPriority(priority);
				}
			}
			return returnStatus;
		}
		
		public void stop() {
			stop = true;
		}
		
	}
	
	class SeekNextProcess extends Job {
		
		private boolean redoTrial;
		private boolean nextTrial;

		public SeekNextProcess(String name) {
			super(name);
		}

		@Override
		protected IStatus run(IProgressMonitor monitor) {
			
			try {
				runTrials();
			} finally {
				// End of the run : the serial port of an Arduino Uno R3 kept open since the last trial is closed,
				// the process of the last trial and its DACQ configuration are released
				ArduinoUnoProcess.closeKeptSerialPort();
				releaseKeptProcess();
			}
			RunStopHandler.refresh();
			return Status.OK_STATUS;
		}
		
		private void runTrials() {
			// Run of a session or of a subject : first trial to run and check of its session
			if(!runProcess && running && !prepareTrialsRun()) running = false;
			while(running) {
				// Set again by the validation dialog of this trial, if it is shown
				redoTrial = false;
				IResource process = selectedResource;
				if(!runProcess && currentTrial == null) running = false;
				if(!runProcess && running) process = ResourceProperties.getAssociatedProcess(currentTrial);
				if(process == null) {
					running = false;
					PlatformUI.getWorkbench().getDisplay().syncExec(new Runnable() {
						@Override
						public void run() {
							String message = NLS.bind(DocometreMessages.NoAssociatedProcess, currentTrial.getLocation().toOSString());
							MessageDialog.openError(PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell(), DocometreMessages.Error, message);
							MessageDialog.openInformation(PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell(), DocometreMessages.Information, DocometreMessages.SchedulerStopped);
						}
					});
				}
				if(running) {
					try {
						runProcessJob = new RunProcessJob(process, currentTrial);
						runProcessJob.schedule();
						runProcessJob.join();
						TrialTimings.step("RunProcessJob joined");
						PlatformUI.getWorkbench().getDisplay().syncExec(new Runnable() {
							@Override
							public void run() {
								ApplicationActionBarAdvisor.pausePendingContributionItem.setText("");
							}
						});
						IStatus status = runProcessJob.getResult();
						if(status.isOK()) if(!runProcess) {
							boolean autoValidateTrial =Activator.getDefault().getPreferenceStore().getBoolean(GeneralPreferenceConstants.AUTO_VALIDATE_TRIALS);
							autoValidateTrial = autoValidateTrial || ResourceProperties.getTrialValidateMode(currentTrial).equals(TrialValidateMode.AUTO);
							if(autoValidateTrial) ResourceProperties.setTrialState((IFolder) currentTrial, true);
							else {
								PlatformUI.getWorkbench().getDisplay().syncExec(new Runnable() {
									@Override
									public void run() {
										ValidateTrialDialog validateTrialDialog = new ValidateTrialDialog(PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell(), currentTrial);
										if(validateTrialDialog.open() == Window.OK) {
											ResourceProperties.setTrialState( (IFolder) currentTrial, validateTrialDialog.getValidateTrial());
											redoTrial = validateTrialDialog.getRedoTrial();
										}
										
									}
								});
							}
							// Trial state is a persistent property : its change is not notified to the experiments view
							ExperimentsView.updateLabels(currentTrial);
						}
					} catch (InterruptedException e) {
						e.printStackTrace();
						Activator.logErrorMessageWithCause(e);
					} finally {
						if(!runProcess) {
							if(!redoTrial) {
								nextTrial = true;
								boolean autoStartTrial = Activator.getDefault().getPreferenceStore().getBoolean(GeneralPreferenceConstants.AUTO_START_TRIALS);
								
								goToNextTrialToRun();
								if(running) autoStartTrial = autoStartTrial || ResourceProperties.getTrialStartMode(currentTrial).equals(TrialStartMode.AUTO);
								
								if(!autoStartTrial && running) {
									PlatformUI.getWorkbench().getDisplay().syncExec(new Runnable() {
										@Override
										public void run() {
											NextTrialDialog nextTrialDialog = new NextTrialDialog(PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell());
											if(nextTrialDialog.open() == IDialogConstants.YES_ID) nextTrial = true;
											else nextTrial = false;
										}
									});
								}
								if(!nextTrial) running = false;
							}
							// Trial redone : the run goes on, unless a stop has been requested meanwhile
						} else running = false;
						TrialTimings.step("Trial validation + next trial (dialogs included)");
					}
				}
			}
		}
		
	}
	
	private static ExperimentScheduler experimentScheduler;
	
	public static ExperimentScheduler getInstance() {
		if(experimentScheduler == null) experimentScheduler = new ExperimentScheduler();
		return experimentScheduler;
	}
	
	private ExperimentScheduler() {
		
	}
	
	public boolean isRunning() {
		return running;
	}
	
	public void stop(boolean pause) {
		if(!pause) {
			boolean stopNow = Activator.getDefault().getPreferenceStore().getBoolean(GeneralPreferenceConstants.STOP_TRIAL_NOW);
			if(stopNow) runProcessJob.stop();
		}
		running = false;
	}
	
	public void run() {
		running = true;
		// Charts are recreated at the beginning of each run : their configuration may have been modified since the previous one
		PlatformUI.getWorkbench().getDisplay().syncExec(RealTimeChartsView::invalidateCharts);
		setFullScreenIfRequired();
		SeekNextProcess seekNextProcess = new SeekNextProcess(DocometreMessages.RunningTrials);
		seekNextProcess.schedule();
	}
	
	/*
	 * Real time charts view in full screen mode, if not already the case, when trials 
	 * are run or a process is tested and if the corresponding general preference is set
	 */
	private void setFullScreenIfRequired() {
		if(selectedResource == null) return;
		if(!runProcess && currentTrial == null) return;
		if(!Activator.getDefault().getPreferenceStore().getBoolean(GeneralPreferenceConstants.RUN_FULL_SCREEN)) return;
		PlatformUI.getWorkbench().getDisplay().syncExec(new Runnable() {
			@Override
			public void run() {
				IWorkbenchWindow workbenchWindow = PlatformUI.getWorkbench().getActiveWorkbenchWindow();
				if(workbenchWindow == null || workbenchWindow.getActivePage() == null) return;
				IViewPart viewPart = workbenchWindow.getActivePage().findView(RealTimeChartsView.ID);
				if(viewPart instanceof RealTimeChartsView) {
					RealTimeChartsView realTimeChartsView = (RealTimeChartsView) viewPart;
					if(!realTimeChartsView.isFullScreen()) realTimeChartsView.setFullScreen(true);
				}
			}
		});
	}

	public void initialize() {
		selectedResource = ExperimentsView.currentSelectedResource;
//		selectedResource = ApplicationActionBarAdvisor.runStopAction.getSelectedResource();
		
		RealTimeChartsView realTimeChartsView = (RealTimeChartsView)PlatformUI.getWorkbench().getActiveWorkbenchWindow().getActivePage().findView(RealTimeChartsView.ID);
		if(realTimeChartsView != null) realTimeChartsView.updateValues(null);

		currentTrial = null;
		currentSession = null;
		runProcess = false;
		runSubject = false;
		sessionsToRun = new ArrayList<>();
		currentSessionIndex = -1;
		
		if(selectedResource == null || !(selectedResource instanceof IResource)) return;
		if(realTimeChartsView != null) realTimeChartsView.updateValues(selectedResource);
		if(ResourceType.isProcess(selectedResource)) {
			runProcess = true;
			currentTrial = null;
			currentSession = null;
		} else if(ResourceType.isTrial(selectedResource)) {
			if(realTimeChartsView != null) {
				realTimeChartsView.updateValues(selectedResource.getParent());
				realTimeChartsView.updateValues(selectedResource.getParent().getParent());
				realTimeChartsView.updateValues(selectedResource.getParent().getParent().getParent());
			}
			IResource processFile = ResourceProperties.getAssociatedProcess(selectedResource);
			if(processFile != null && realTimeChartsView != null) realTimeChartsView.updateValues(processFile);
			currentTrial = selectedResource;
			currentSession = selectedResource.getParent();
		} else if(ResourceType.isSession(selectedResource)) {
			if(realTimeChartsView != null) {
				realTimeChartsView.updateValues(selectedResource.getParent());
				realTimeChartsView.updateValues(selectedResource.getParent().getParent());
			}
			// First trial not done : the session is checked when it is run (an undone trial without process stops the run)
			currentTrial = getFirstUndoneTrial(selectedResource, false);
			currentSession = selectedResource;
			updateRealTimeChartsView(realTimeChartsView);
		} else if(ResourceType.isSubject(selectedResource)) {
			runSubject = true;
			if(realTimeChartsView != null) realTimeChartsView.updateValues(selectedResource.getParent());
			// First trial not done of the sessions to run (warnings are displayed when the subject is run)
			sessionsToRun = SessionsOrder.getSessionsToRun((IContainer) selectedResource, false);
			goToFirstUndoneTrialOfSessionsToRun(0);
			updateRealTimeChartsView(realTimeChartsView);
		} 
	}
	
	/*
	 * Current session and trial : first trial not done of the sessions to run of the subject, from session of
	 * index firstSessionIndex. Current trial is null if all these trials are done.
	 */
	private void goToFirstUndoneTrialOfSessionsToRun(int firstSessionIndex) {
		currentTrial = null;
		currentSession = null;
		currentSessionIndex = -1;
		for (int i = firstSessionIndex; i < sessionsToRun.size(); i++) {
			IFolder session = sessionsToRun.get(i);
			if(!session.exists()) continue;
			IResource trial = getFirstUndoneTrial(session, false);
			if(trial != null) {
				currentSessionIndex = i;
				currentSession = session;
				currentTrial = trial;
				return;
			}
		}
	}
	
	/*
	 * Beginning of the run of a session or of a subject (called by the scheduler job) : first trial to run,
	 * sessions to run of a subject, and check of the session of the first trial. The first trial to run is
	 * the one selected (possibly with the navigation buttons) if it is not done, otherwise the first trial
	 * not done. A trial explicitly selected is run, even if it is done.
	 * Return false if the run must not start.
	 */
	private boolean prepareTrialsRun() {
		if(ResourceType.isTrial(selectedResource)) return currentTrial != null;
		boolean currentTrialToRun = currentTrial != null && currentTrial.exists() && !ResourceProperties.isTrialDone((IFolder) currentTrial);
		if(runSubject) {
			// Sessions order file may have been modified since the subject has been selected
			sessionsToRun = SessionsOrder.getSessionsToRun((IContainer) selectedResource, true);
			currentSessionIndex = currentSession == null ? -1 : sessionsToRun.indexOf(currentSession);
			if(currentSessionIndex < 0 || !currentTrialToRun) {
				goToFirstUndoneTrialOfSessionsToRun(0);
				if(currentTrial == null) {
					displayAllSessionsDoneMessage();
					return false;
				}
				updateRealTimeChartsView();
			}
		} else {
			if(currentSession == null || !currentSession.exists()) return false;
			if(!currentTrialToRun) {
				currentTrial = getFirstUndoneTrial(currentSession, false);
				if(currentTrial == null) {
					displayMessage(NLS.bind(DocometreMessages.SessionAllTrialsDone, currentSession.getName(), currentSession.getParent().getName()));
					return false;
				}
				updateRealTimeChartsView();
			}
		}
		return checkSession(currentSession);
	}
	
	/*
	 * Next trial to run by the scheduler at the end of a trial : next trial not done of the current session,
	 * then trials not done of this session from its first one (trials not validated), then, when a subject is
	 * run, first trial not done of the next sessions to run. A session reached is checked (see checkSession()) :
	 * the run is stopped if it is not valid. The run is also stopped when all the trials have been done.
	 * If a stop has been requested, the next trial is only selected (the session reached will be checked
	 * when the run starts again).
	 */
	private void goToNextTrialToRun() {
		if(currentTrial == null) return;
		boolean stopRequested = !running;
		IResource nextTrial = getTrial(currentTrial, true);
		if(nextTrial == null) nextTrial = getFirstUndoneTrial(currentSession, false);
		if(nextTrial != null) {
			currentTrial = nextTrial;
			updateRealTimeChartsView();
			return;
		}
		if(runSubject) {
			IResource previousSession = currentSession;
			IResource previousTrial = currentTrial;
			goToFirstUndoneTrialOfSessionsToRun(currentSessionIndex + 1);
			if(currentTrial != null) {
				updateRealTimeChartsView();
				if(!stopRequested) {
					Activator.logInfoMessage(NLS.bind(DocometreMessages.SessionsOrder_NextSession, previousSession.getName(), currentSession.getName()), ExperimentScheduler.class);
					if(!checkSession(currentSession)) running = false;
				}
				return;
			}
			// All sessions done : last trial run stays the current one
			currentSession = previousSession;
			currentTrial = previousTrial;
			currentSessionIndex = sessionsToRun.indexOf(currentSession);
			running = false;
			displayAllSessionsDoneMessage();
			return;
		}
		running = false;
		if(ResourceType.isSession(selectedResource)) displayMessage(NLS.bind(DocometreMessages.SessionAllTrialsDone, currentSession.getName(), currentSession.getParent().getName()));
		else displayMessage(DocometreMessages.CantFindNextTrialMessage);
	}
	
	/*
	 * End of the run of a subject : the message tells whether only the sessions of its sessions order file
	 * or all its sessions have been run
	 */
	private void displayAllSessionsDoneMessage() {
		IContainer subject = (IContainer) selectedResource;
		if(SessionsOrder.isUsedToRun(subject)) displayMessage(NLS.bind(DocometreMessages.SessionsOrder_SessionsOfFileDone, subject.getName()));
		else displayMessage(NLS.bind(DocometreMessages.SessionsOrder_AllSessionsDone, subject.getName()));
	}
	
	/*
	 * Check of a session reached by the run of a session or of a subject : its trials must be numbered from 1
	 * without gap, and its trials not done must have an associated process. Otherwise an error message is
	 * displayed and written in the messages view, and false is returned (the run must be stopped).
	 */
	private boolean checkSession(IResource session) {
		List<IFolder> trials = getTrials(session);
		int[] numbers = new int[trials.size()];
		for (int i = 0; i < numbers.length; i++) numbers[i] = TrialNames.getNumber(trials.get(i));
		String message = null;
		int missingNumber = TrialNames.getFirstMissingNumber(numbers);
		if(missingNumber > 0) message = NLS.bind(DocometreMessages.TrialsNumberingGapMessage, session.getFullPath().toOSString(), TrialNames.getLabel(missingNumber));
		else {
			for (IFolder trial : trials) {
				if(!ResourceProperties.isTrialDone(trial) && ResourceProperties.getAssociatedProcess(trial) == null) {
					message = NLS.bind(DocometreMessages.UndoneTrialWithoutProcessMessage, TrialNames.getLabel(trial), session.getFullPath().toOSString());
					break;
				}
			}
		}
		if(message == null) return true;
		Activator.logErrorMessage(message);
		displayError(message);
		return false;
	}
	
	private IResource getTrial(IResource trial, boolean next) {
		int currentTrialNumber = TrialNames.getNumber(trial);
		int nextTrialNumber = next?currentTrialNumber + 1:currentTrialNumber - 1;
		IResource nextTrial = ((IFolder)currentSession).findMember(TrialNames.getName(nextTrialNumber));
		while(nextTrial != null && ResourceProperties.isTrialDone((IFolder) nextTrial)) {
			nextTrialNumber = next?nextTrialNumber + 1:nextTrialNumber - 1;
			nextTrial = ((IFolder)currentSession).findMember(TrialNames.getName(nextTrialNumber));
		}
		return nextTrial;
    }

	public void nextTrial() {
		if(currentTrial != null) {
			IResource nextTrial = getTrial(currentTrial, true);
			if(nextTrial == null) nextTrial = getFirstUndoneTrial(currentTrial.getParent(), true);
			if(nextTrial == null) {
				running = false;
				displayMessage(DocometreMessages.CantFindNextTrialMessage);
			}
			else {
				currentTrial = nextTrial;
				updateRealTimeChartsView();
			}
		}
	}

	public void previousTrial() {
		if(currentTrial != null) {
			IResource previousTrial = getTrial(currentTrial, false);
			if(previousTrial == null) {
				running = false;
				displayMessage(DocometreMessages.CantFindPreviousTrialMessage);
			}
			else {
				currentTrial = previousTrial;
				updateRealTimeChartsView();
			}
		}
	}

	public void gotoLastTrial() {
		if(currentTrial != null) computeTrial(true);
	}

	public void gotoFirstTrial() {
		if(currentTrial != null) computeTrial(false);
	}
	
	private void computeTrial(boolean next) {
		IResource originalTrial = currentTrial;
		IResource trial = currentTrial;
		while (trial != null) {
			trial = getTrial(trial, next);
			if(trial != null) originalTrial = trial;
		}
		if(originalTrial == currentTrial) {
			String message = DocometreMessages.CantFindFirstTrialMessage;
			if(next) message = DocometreMessages.CantFindLastTrialMessage;
			MessageDialog.openWarning(PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell(), DocometreMessages.Warning, message);
		}
		else {
			currentTrial = originalTrial;
			updateRealTimeChartsView();
		}
	}
	
	/*
	 * Trials of a session, sorted by their numbers
	 */
	private static List<IFolder> getTrials(IResource session) {
		List<IFolder> trials = new ArrayList<>();
		if(!(session instanceof IContainer) || !session.exists()) return trials;
		try {
			for (IResource member : ((IContainer)session).members()) {
				if(ResourceType.isTrial(member)) trials.add((IFolder) member);
			}
		} catch (CoreException e) {
			Activator.logErrorMessageWithCause(e);
			e.printStackTrace();
		}
		Collections.sort(trials, (trial1, trial2) -> Integer.compare(TrialNames.getNumber(trial1), TrialNames.getNumber(trial2)));
		return trials;
	}
	
	/*
	 * First trial not done of a session (with an associated process if withProcessOnly is true), null if none
	 */
	private static IResource getFirstUndoneTrial(IResource session, boolean withProcessOnly) {
		for (IFolder trial : getTrials(session)) {
			if(ResourceProperties.isTrialDone(trial)) continue;
			if(withProcessOnly && ResourceProperties.getAssociatedProcess(trial) == null) continue;
			return trial;
		}
		return null;
	}
	
	private void displayMessage(String message) {
		PlatformUI.getWorkbench().getDisplay().syncExec(new Runnable() {
			@Override
			public void run() {
				MessageDialog.openInformation(PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell(), DocometreMessages.Information, message);
			}
		});
	}
	
	private void displayError(String message) {
		PlatformUI.getWorkbench().getDisplay().syncExec(new Runnable() {
			@Override
			public void run() {
				MessageDialog.openError(PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell(), DocometreMessages.Error, message);
			}
		});
	}
	
	private void updateRealTimeChartsView() {
		PlatformUI.getWorkbench().getDisplay().syncExec(new Runnable() {
			@Override
			public void run() {
				RealTimeChartsView realTimeChartsView = (RealTimeChartsView)PlatformUI.getWorkbench().getActiveWorkbenchWindow().getActivePage().findView(RealTimeChartsView.ID);
				updateRealTimeChartsView(realTimeChartsView);
			}
		});
	}
	
	/*
	 * Session, trial and process displayed by the real time charts view, if it is opened (UI thread).
	 * Values are not reset when there is no trial or process (updateValues(null) resets all values).
	 */
	private void updateRealTimeChartsView(RealTimeChartsView realTimeChartsView) {
		if(realTimeChartsView == null) return;
		if(currentSession != null) realTimeChartsView.updateValues(currentSession);
		if(currentTrial == null) return;
		realTimeChartsView.updateValues(currentTrial);
		IResource process = ResourceProperties.getAssociatedProcess(currentTrial);
		if(process != null) realTimeChartsView.updateValues(process);
	}
	
	public int getCurrentTrialNumber() {
		if(currentTrial == null) return 0;
		return TrialNames.getNumber(currentTrial);
	}

}
