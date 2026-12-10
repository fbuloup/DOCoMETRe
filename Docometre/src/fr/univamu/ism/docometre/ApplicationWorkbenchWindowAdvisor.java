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

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import org.eclipse.core.commands.operations.IOperationHistory;
import org.eclipse.e4.ui.model.application.ui.basic.MTrimBar;
import org.eclipse.e4.ui.model.application.ui.basic.MTrimmedWindow;
import org.eclipse.e4.ui.model.application.ui.basic.MWindow;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IPartListener2;
import org.eclipse.ui.IPartService;
import org.eclipse.ui.IWorkbenchPartReference;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.WorkbenchException;
import org.eclipse.ui.application.ActionBarAdvisor;
import org.eclipse.ui.application.IActionBarConfigurer;
import org.eclipse.ui.application.IWorkbenchWindowConfigurer;
import org.eclipse.ui.application.WorkbenchWindowAdvisor;

import fr.univamu.ism.docometre.consoles.DocometreConsole;
import fr.univamu.ism.docometre.preferences.GeneralPreferenceConstants;

public class ApplicationWorkbenchWindowAdvisor extends WorkbenchWindowAdvisor {

	// Startup timings : parts (views, editors) opened during startup, see StartupWatchdog
	private IPartService startupPartService;
	private IPartListener2 startupPartListener = new IPartListener2() {
		@Override
		public void partOpened(IWorkbenchPartReference partRef) {
			if(StartupWatchdog.isRunning()) StartupWatchdog.mark("Part opened : " + partRef.getId()); //$NON-NLS-1$
			else removeStartupPartListener();
		}
	};

    public ApplicationWorkbenchWindowAdvisor(IWorkbenchWindowConfigurer configurer) {
        super(configurer);
        configurer.setTitle("DOCoMETRe " + Activator.getDefault().getVersion() + " - " + ChooseWorkspaceData.getInstance().getSelection()); //$NON-NLS-1$
    }

    public ActionBarAdvisor createActionBarAdvisor(IActionBarConfigurer configurer) {
    	StartupWatchdog.mark("createActionBarAdvisor"); //$NON-NLS-1$
        return new ApplicationActionBarAdvisor(configurer);
    }
    
    public void preWindowOpen() {
    	StartupWatchdog.mark("preWindowOpen"); //$NON-NLS-1$
    	addStartupPartListener();
        IWorkbenchWindowConfigurer configurer = getWindowConfigurer();
        configurer.setInitialSize(new Point(400, 300));
        configurer.setShowCoolBar(true);
        configurer.setShowStatusLine(true);
        configurer.setShowProgressIndicator(true);
        configurer.setShowPerspectiveBar(true);
        DocometreConsole.createInstance();
		Activator.logInfoMessage(DocometreMessages.CurrentWorkspace + DocometreApplication.WORKSPACE_PATH, DocometreApplication.class);
        Activator.logInfoMessage("Locale : " + Locale.getDefault(),  getClass());
        if(!Languages.isRelaunchPossible())
        	Activator.logInfoMessage("Preferred language : " + Languages.getPreferredLanguage() + " - Language argument (-nl) : " + Languages.getLanguageArgument() + " - Relaunch possible : false",  getClass());
		Activator.logInfoMessage(DocometreMessages.RuntimeFolder + System.getProperty("user.dir"), getClass());
		// Plug-ins loaded in several versions (remains of old updates) : warning in messages view
		DuplicateBundlesChecker.logWarning();
		StartupWatchdog.mark("preWindowOpen : duplicate plug-ins checked"); //$NON-NLS-1$
        try {
			if(Activator.getDefault().getPreferenceStore().getBoolean(GeneralPreferenceConstants.REDIRECT_STD_ERR_OUT_TO_FILE)) {
				String filePath = Activator.getDefault().getPreferenceStore().getString(GeneralPreferenceConstants.STD_ERR_OUT_FILE);
				File consoleFile = new File(filePath);
				FileOutputStream consoleFileOutputStream = new FileOutputStream(consoleFile, true);
				PrintStream pst = new PrintStream(consoleFileOutputStream, true);
				System.setOut(pst);
				System.setErr(pst);
				SimpleDateFormat now = new SimpleDateFormat("HH:mm:ss.SSS YYYY-MM-dd", Locale.getDefault());
				// Let these System.outs be !
				System.out.println("\n****************************************************");
				System.out.println("This is std and err log file for DOCoMETRe session : " + now.format(new Date()));
			}	
		} catch (IOException e) {
			Activator.logErrorMessage("Error in \"REDIRECT_STD_ERR_OUT_TO_FILE\"");
			Activator.logErrorMessageWithCause(e);
			e.printStackTrace();
		}  
        StartupWatchdog.mark("preWindowOpen end"); //$NON-NLS-1$
    }
    
    /*
     * Startup timings : listener of the parts opened during startup
     */
    private void addStartupPartListener() {
    	if(startupPartService != null || !StartupWatchdog.isRunning()) return;
    	try {
    		IPartService partService = getWindowConfigurer().getWindow().getPartService();
    		if(partService == null) return;
    		partService.addPartListener(startupPartListener);
    		startupPartService = partService;
    	} catch (Throwable throwable) {
    		// Part service not available yet : added in postWindowCreate
    	}
    }
    
    private void removeStartupPartListener() {
    	if(startupPartService == null) return;
    	IPartService partService = startupPartService;
    	startupPartService = null;
    	try {
    		partService.removePartListener(startupPartListener);
    	} catch (Throwable throwable) {
    		// Window closed
    	}
    }
    
    @Override
    public void postWindowCreate() {
    	StartupWatchdog.mark("postWindowCreate"); //$NON-NLS-1$
    	addStartupPartListener();
    	super.postWindowCreate();
    }
    
    @Override
    public void postWindowRestore() throws WorkbenchException {
    	StartupWatchdog.mark("postWindowRestore"); //$NON-NLS-1$
    	super.postWindowRestore();
    }
    
    @Override
    public void openIntro() {
    	StartupWatchdog.mark("openIntro"); //$NON-NLS-1$
    	super.openIntro();
    	StartupWatchdog.mark("openIntro end"); //$NON-NLS-1$
    }

	@Override
    public void postWindowOpen() {
		StartupWatchdog.mark("postWindowOpen"); //$NON-NLS-1$
		
		// The workbench model (workbench.xmi) is persisted with the trim bars visibility :
		// if the application was closed while in full screen mode (see RealTimeChartsView),
		// the status line trim bar is restored hidden. Force it visible.
		MWindow window = getWindowConfigurer().getWindow().getService(MWindow.class);
		if(window instanceof MTrimmedWindow) {
			for (MTrimBar trimBar : ((MTrimmedWindow)window).getTrimBars()) {
				if("org.eclipse.ui.trim.status".equals(trimBar.getElementId())) trimBar.setVisible(true);
			}
		}
		
		int historyLimit = Activator.getDefault().getPreferenceStore().getInt(GeneralPreferenceConstants.PREF_UNDO_LIMIT);
		PlatformUI.getWorkbench().getOperationSupport().getOperationHistory().setLimit(IOperationHistory.GLOBAL_UNDO_CONTEXT, historyLimit);
		UndoRedoUserApprover promptingUserApprover = new UndoRedoUserApprover(IOperationHistory.GLOBAL_UNDO_CONTEXT);
		PlatformUI.getWorkbench().getOperationSupport().getOperationHistory().addOperationApprover(promptingUserApprover);
		
		// Plug-ins loaded in several versions (remains of old updates) : dialog, once the window is displayed
		if(DuplicateBundlesChecker.hasDuplicateBundles()) {
			Shell shell = getWindowConfigurer().getWindow().getShell();
			shell.getDisplay().asyncExec(() -> {
				if(!shell.isDisposed()) DuplicateBundlesChecker.openDialog(shell);
			});
		}
		StartupWatchdog.mark("postWindowOpen end"); //$NON-NLS-1$
    }
	
	
	
}
