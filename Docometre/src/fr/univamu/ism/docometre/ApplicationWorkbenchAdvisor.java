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
package fr.univamu.ism.docometre;

import java.lang.reflect.InvocationTargetException;

import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.commands.ExecutionException;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.FileLocator;
import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.core.runtime.Path;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.IJobChangeEvent;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.core.runtime.jobs.JobChangeAdapter;
import org.eclipse.core.runtime.preferences.DefaultScope;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.e4.ui.model.application.MApplication;
import org.eclipse.e4.ui.model.application.ui.MUILabel;
import org.eclipse.emf.common.util.TreeIterator;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.ProgressMonitorDialog;
import org.eclipse.jface.operation.IRunnableWithProgress;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.jface.preference.PreferenceManager;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IViewPart;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchPreferenceConstants;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.application.IWorkbenchConfigurer;
import org.eclipse.ui.application.IWorkbenchWindowConfigurer;
import org.eclipse.ui.application.WorkbenchAdvisor;
import org.eclipse.ui.application.WorkbenchWindowAdvisor;

import fr.univamu.ism.docometre.analyse.MathEngineFactory;
import fr.univamu.ism.docometre.chartxyz.GLPreloader;
import fr.univamu.ism.docometre.dacqsystems.ExperimentScheduler;
import fr.univamu.ism.docometre.dacqsystems.adwin.ADWinDACQConfigurationProperties;
import fr.univamu.ism.docometre.dacqsystems.arduinouno.ArduinoUnoDACQConfigurationProperties;
import fr.univamu.ism.docometre.handlers.StartStopMathEngineHandler;
import fr.univamu.ism.docometre.preferences.GeneralPreferenceConstants;
import fr.univamu.ism.docometre.views.RealTimeChartsView;

public class ApplicationWorkbenchAdvisor extends WorkbenchAdvisor {

    private IStatus jobStatus;
	private int jobState;

	public WorkbenchWindowAdvisor createWorkbenchWindowAdvisor(IWorkbenchWindowConfigurer configurer) {
		StartupWatchdog.mark("createWorkbenchWindowAdvisor"); //$NON-NLS-1$
        return new ApplicationWorkbenchWindowAdvisor(configurer);
    }

	public String getInitialWindowPerspectiveId() {
		return DesignPerspective.ID;
	}
	
	@SuppressWarnings("deprecation")
	@Override
	public void initialize(IWorkbenchConfigurer configurer) {
		StartupWatchdog.mark("WorkbenchAdvisor.initialize"); //$NON-NLS-1$
		super.initialize(configurer);
		boolean showTraditionalTabs = Activator.getDefault().getPreferenceStore().getBoolean(GeneralPreferenceConstants.SHOW_TRADITIONAL_STYLE_TABS);
		PlatformUI.getPreferenceStore().setValue(IWorkbenchPreferenceConstants.SHOW_TRADITIONAL_STYLE_TABS, showTraditionalTabs);
		configurer.setSaveAndRestore(true);
	}
	
	@Override
	public void preStartup() {
		StartupWatchdog.mark("preStartup"); //$NON-NLS-1$
		super.preStartup();
		// Menus and toolbars contributed in plugin.xml are in application model now, not yet rendered
		updateIconsForTheme();
		StartupWatchdog.mark("preStartup : icons updated for theme"); //$NON-NLS-1$
		// Trials folders of previous versions (e.g. "Essai n°N") are renamed "Trial_N", before editors
		// of their files are restored
		migrateTrialsFolders();
		StartupWatchdog.mark("preStartup : trials folders migration checked"); //$NON-NLS-1$
		// Loading of the "SWT + OpenGL v2" charts library (a few seconds) at startup rather than when the first chart is shown :
		// macOS : now, in the user interface thread (splash screen still displayed). Windows and Linux : in background,
		// after the end of startup (see postStartup and GLPreloader)
		if(Activator.useOpenGLV2() && GLPreloader.isInUserInterfaceThread()) GLPreloader.start();
		StartupWatchdog.mark("preStartup end"); //$NON-NLS-1$
	}
	
	/*
	 * Rename trials folders of previous versions (e.g. "Essai n°N") to "Trial_N".
	 * Only done once, the first time a workspace is opened with this version : a progress dialog
	 * ("Migration to the new names of trials folders") is then displayed as renaming may take time.
	 */
	private void migrateTrialsFolders() {
		try {
			if(!TrialNames.hasLegacyTrialsInWorkspace()) return;
			// No workbench window yet : dialog without parent, kept above splash screen
			ProgressMonitorDialog progressMonitorDialog = new ProgressMonitorDialog(null) {
				{
					setShellStyle(getShellStyle() | SWT.ON_TOP);
				}
				@Override
				protected void configureShell(Shell shell) {
					super.configureShell(shell);
					shell.setText(DocometreMessages.TrialNames_MigrationTaskTitle);
				}
			};
			progressMonitorDialog.run(true, false, new IRunnableWithProgress() {
				@Override
				public void run(IProgressMonitor monitor) throws InvocationTargetException, InterruptedException {
					TrialNames.migrateWorkspace(monitor);
				}
			});
		} catch (Exception e) {
			Activator.logErrorMessageWithCause(e);
			e.printStackTrace();
		}
	}
	
	/*
	 * Icons declared in plugin.xml (commands, views...) do not follow theme :
	 * in dark theme, use their light variant (e.g. icons/pan_dark.png), if any.
	 * Otherwise restore original icons (application model is persisted).
	 */
	private void updateIconsForTheme() {
		MApplication application = PlatformUI.getWorkbench().getService(MApplication.class);
		if(application == null) return;
		String prefix = "platform:/plugin/" + Activator.PLUGIN_ID + "/";
		TreeIterator<EObject> iterator = ((EObject) application).eAllContents();
		while (iterator.hasNext()) {
			EObject eObject = iterator.next();
			if(!(eObject instanceof MUILabel)) continue;
			MUILabel uiLabel = (MUILabel) eObject;
			String iconURI = uiLabel.getIconURI();
			if(iconURI == null || !iconURI.startsWith(prefix)) continue;
			// Original icon path (model may hold a dark variant from previous session)
			String path = iconURI.substring(prefix.length()).replace("_dark.", ".");
			String darkPath = Activator.getDarkImagePath(path);
			if(ThemeColors.isDarkTheme() && FileLocator.find(Activator.getDefault().getBundle(), new Path(darkPath), null) != null) path = darkPath;
			if(!iconURI.equals(prefix + path)) uiLabel.setIconURI(prefix + path);
		}
	}
	
	@Override
	public void postStartup() {
		StartupWatchdog.mark("postStartup"); //$NON-NLS-1$
		// Model elements restored from previous session and already rendered
		updateIconsForTheme();
		StartupWatchdog.mark("postStartup : icons updated for theme"); //$NON-NLS-1$
		PreferenceManager preferenceManager = PlatformUI.getWorkbench().getPreferenceManager( );
		preferenceManager.remove( "org.eclipse.equinox.security.ui.category" ); //$NON-NLS-1$
		preferenceManager.remove( "org.eclipse.equinox.security.ui.storage" ); //$NON-NLS-1$
		preferenceManager.remove( "org.eclipse.help.ui.browsersPreferencePage" ); //$NON-NLS-1$
		preferenceManager.remove( "org.eclipse.ui.internal.console.ansi.preferences.AnsiConsolePreferencePage" ); //$NON-NLS-1$
		preferenceManager.remove("org.eclipse.equinox.internal.p2.ui.sdk.ProvisioningPreferencePage/org.eclipse.equinox.internal.p2.ui.sdk.TrustPreferencePage"); //$NON-NLS-1$
		StartupWatchdog.mark("postStartup : preference pages read"); //$NON-NLS-1$
		if(!Boolean.getBoolean("DEV")) {
			// We are not in dev mode
			// Get first launch flag
			IPreferenceStore preferenceStore = Activator.getDefault().getPreferenceStore();
			boolean firstLaunch = !preferenceStore.contains(GeneralPreferenceConstants.FIRST_LAUNCH) || preferenceStore.getBoolean(GeneralPreferenceConstants.FIRST_LAUNCH);
			if(firstLaunch) {
				Activator.logInfoMessage("This is first launch", getClass());
				// Set prefs at first launch
				IEclipsePreferences defaults = DefaultScope.INSTANCE.getNode(Activator.PLUGIN_ID);
				preferenceStore.putValue(ADWinDACQConfigurationProperties.LIBRARIES_ABSOLUTE_PATH.getKey(), defaults.get(ADWinDACQConfigurationProperties.LIBRARIES_ABSOLUTE_PATH.getKey(), ""));
				preferenceStore.putValue(ArduinoUnoDACQConfigurationProperties.LIBRARIES_ABSOLUTE_PATH.getKey(),  defaults.get(ArduinoUnoDACQConfigurationProperties.LIBRARIES_ABSOLUTE_PATH.getKey(), ""));
				preferenceStore.putValue(GeneralPreferenceConstants.MATLAB_SCRIPTS_LOCATION, defaults.get(GeneralPreferenceConstants.MATLAB_SCRIPTS_LOCATION, ""));
				preferenceStore.putValue(GeneralPreferenceConstants.PYTHON_SCRIPTS_LOCATION, defaults.get(GeneralPreferenceConstants.PYTHON_SCRIPTS_LOCATION, ""));
				preferenceStore.putValue(GeneralPreferenceConstants.FIRST_LAUNCH, "false");
				getWorkbenchConfigurer().getWorkbench().getActiveWorkbenchWindow().getShell().setMaximized(true);
			}
		}
		// End of startup : timings logged, watchdog stopped
		StartupWatchdog.stop();
		// Windows and Linux : loading of the "SWT + OpenGL v2" charts library in background, a few seconds after
		// the end of startup, so that it does not slow down the creation of the workbench window (see GLPreloader)
		if(Activator.useOpenGLV2() && !GLPreloader.isInUserInterfaceThread()) GLPreloader.startAfterStartup(PlatformUI.getWorkbench().getDisplay());
	}
	
	@Override
	public boolean preShutdown() {
		try {
			if(ExperimentScheduler.getInstance().isRunning()) return false;
			// Leave full screen mode before closing so that trim bars visibility is restored
			// before the workbench model is saved (RealTimeChartsView.setFullScreen(false))
			IWorkbenchPage activePage = PlatformUI.getWorkbench().getActiveWorkbenchWindow().getActivePage();
			IViewPart realTimeChartsView = activePage == null ? null : activePage.findView(RealTimeChartsView.ID);
			if(realTimeChartsView instanceof RealTimeChartsView && ((RealTimeChartsView)realTimeChartsView).isFullScreen()) {
				((RealTimeChartsView)realTimeChartsView).setFullScreen(false);
			}
			boolean doClose = true;
			try {
				PlatformUI.getWorkbench().getProgressService().busyCursorWhile(new IRunnableWithProgress() {
					@Override
					public void run(IProgressMonitor monitor) throws InvocationTargetException, InterruptedException {
						IProject[] projects =ResourcesPlugin.getWorkspace().getRoot().getProjects();
						monitor.beginTask("", projects.length);
						for (IProject project : projects) {
							ResourceProperties.savePropertiesToFile(project);
							monitor.done();
							if(monitor.isCanceled()) break;
						}
						
					}
				});
			} catch (InvocationTargetException | InterruptedException e) {
				Activator.logErrorMessageWithCause(e);
				e.printStackTrace();
				if(e instanceof InterruptedException) doClose = false;
			} 
			if(!doClose) return false;
			
			jobStatus = null;
			jobState = Job.NONE;
			long dt = 0;
			IProgressMonitor monitor = new NullProgressMonitor();
			ResourcesPlugin.getWorkspace().save(true, monitor);
			if(MathEngineFactory.getMathEngine().isStarted()) {
				Job startStopMathEngineJob = (Job) StartStopMathEngineHandler.getInstance().execute(new ExecutionEvent());
				startStopMathEngineJob.addJobChangeListener(new JobChangeAdapter() {
					@Override
					public void running(IJobChangeEvent event) {
						jobState = Job.RUNNING;
					}
					@Override
					public void done(IJobChangeEvent event) {
						jobStatus = startStopMathEngineJob.getResult();
					}
				});
				long t0 = System.currentTimeMillis();
				while (jobStatus == null && dt <= 60000) { // 60s timeout
					if(jobState != Job.RUNNING) dt = System.currentTimeMillis() - t0;
					else {
						t0 = System.currentTimeMillis();
						dt = 0;
					}
					if (!getWorkbenchConfigurer().getWorkbench().getDisplay().readAndDispatch()) {
						getWorkbenchConfigurer().getWorkbench().getDisplay().sleep();
					}
				}
			}
			
			if(Status.CANCEL_STATUS.equals(jobStatus) || (jobStatus == null && dt > 60000)) {
				if(Status.CANCEL_STATUS.equals(jobStatus)) Activator.logInfoMessage("Job \"" + DocometreMessages.MathEngineStartStop + "\" : " + DocometreMessages.OperationCanceledByUser, getClass());
				if(jobStatus == null && dt > 60000) Activator.logInfoMessage("Job \"" + DocometreMessages.MathEngineStartStop + "\" : " + DocometreMessages.TimedOut, getClass());
				return false;
			}
			
			IPath workspaceLocation = ResourcesPlugin.getWorkspace().getRoot().getLocation();
			IPath lockPath = workspaceLocation.append(".metadata").append("workspace.locker");
			if(lockPath.toFile().exists()) {
				if(!lockPath.toFile().delete()) MessageDialog.openError(getWorkbenchConfigurer().getWorkbench().getActiveWorkbenchWindow().getShell(), DocometreMessages.Error, DocometreMessages.UnableDeleteLockerFile);
			}
			
			return super.preShutdown();
			
		} catch (CoreException | ExecutionException e) {
			e.printStackTrace();
		}
		
		return false;
	}
}
