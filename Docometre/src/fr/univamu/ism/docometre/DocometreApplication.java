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
import java.net.URL;

import org.eclipse.core.runtime.Platform;
import org.eclipse.equinox.app.IApplication;
import org.eclipse.equinox.app.IApplicationContext;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.resource.JFaceResources;
import org.eclipse.jface.window.Window;
import org.eclipse.osgi.service.datalocation.Location;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Listener;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.PlatformUI;

import fr.univamu.ism.docometre.chartxyz.CurveStyles;
import fr.univamu.ism.docometre.preferences.GeneralPreferenceConstants;

/**
 * This class controls all aspects of the application's execution
 */
public class DocometreApplication implements IApplication {
	
	public static final Integer EXIT_ERROR = Integer.valueOf(-1);
	
	public static String COURIER_NEW = "COURIER_NEW";
	public static String COURIER_NEW_BOLD = "COURIER_NEW_BOLD";
	
	public static String WHITE = "WHITE";
	public static String BLACK = "BLACK";
	public static String RED = "RED";
	public static String GREEN = "GREEN";
	public static String BLUE = "BLUE";
	public static String ORANGE = "ORANGE";
	public static String MAROON = "MAROON";
	
	public static String WORKSPACE_PATH;
	
//	private static RGB[] rgbs = new RGB[] { 
//			new RGB(CurveStyles.PALETTE[0]., 0, 0)
//			,  // blue
//            new RGB(255, 153, 51),  // orange
//            new RGB(115, 230, 115), // green
//            new RGB(242, 102, 128), // pinkish red
//            new RGB(191, 140, 255), // purple
//            new RGB(255, 230, 76),  // yellow
//            new RGB(76, 230, 230),  // cyan
//            new RGB(230, 230, 230), // light gray
//			new RGB(255,   0,   0),
//			new RGB(  0, 255,   0),
//			new RGB(  0,   0, 255),
//			new RGB(255, 255,   0),
//			new RGB(  0, 255, 255),
//			new RGB(255,   0, 255),
//			new RGB(255, 128,   0),
//			new RGB(128, 128, 128),
//			new RGB(160,  96,  32),
//			new RGB( 96, 160,  32),
//			new RGB( 32,  96, 160),
//			new RGB(109,  29, 115),
//			new RGB(255, 170,   0),
//			new RGB(153, 145,  38),
//			new RGB(255, 128, 145),
//			new RGB( 54, 184, 217)
//		};
//	private static int maxColors = rgbs.length;;

	/*
	 * (non-Javadoc)
	 * 
	 * @see org.eclipse.equinox.app.IApplication#start(org.eclipse.equinox.app.
	 * IApplicationContext)
	 */
	public Object start(IApplicationContext context) throws Exception {
		StartupWatchdog.mark("Application start"); //$NON-NLS-1$
		// Linux, Wayland session : DOCoMETRe is relaunched with GDK_BACKEND=x11, as OpenGL charts
		// only support the X11 backend of GTK (see LinuxDisplayBackend)
		if(LinuxDisplayBackend.relaunchWithX11Backend()) return IApplication.EXIT_OK;
		// Language is set by framework at startup : relaunch if chosen language is not current one
		String relaunchCommandLine = Languages.getStartupRelaunchCommandLine();
		if(relaunchCommandLine != null) {
			// macOS : relaunch through LaunchServices, the relaunch of the native launcher may fail (see MacOSRelauncher)
			if(MacOSRelauncher.scheduleRelaunch(Languages.getRelaunchProgramArguments(Languages.getPreferredLanguage()))) return IApplication.EXIT_OK;
			System.setProperty(IApplicationContext.EXIT_DATA_PROPERTY, relaunchCommandLine);
			return IApplication.EXIT_RELAUNCH;
		}
		
		Display display = PlatformUI.createDisplay();
		
		JFaceResources.getFontRegistry().put(COURIER_NEW, new FontData[]{ new FontData("Courier New", 12, SWT.NORMAL)});
		JFaceResources.getFontRegistry().put(COURIER_NEW_BOLD, new FontData[]{ new FontData("Courier New", 12, SWT.BOLD)});
		
		JFaceResources.getColorRegistry().put(WHITE, new RGB(255, 255, 255));
		JFaceResources.getColorRegistry().put(BLACK, new RGB(0, 0, 0));
		JFaceResources.getColorRegistry().put(RED, new RGB(202, 0, 42));
		JFaceResources.getColorRegistry().put(GREEN, new RGB(61, 119, 91));
		JFaceResources.getColorRegistry().put(BLUE, new RGB(0, 0, 255));
		JFaceResources.getColorRegistry().put(ORANGE, new RGB(255, 102, 0));
		JFaceResources.getColorRegistry().put(MAROON, new RGB(122, 0, 0));
		
		for (int i = 0; i < CurveStyles.PALETTE.length; i++) {
			RGB rgbData = new RGB(CurveStyles.PALETTE[i].toRGB()[0], CurveStyles.PALETTE[i].toRGB()[1], CurveStyles.PALETTE[i].toRGB()[2]);
			JFaceResources.getColorRegistry().put(String.valueOf(i), rgbData);
		}
		
		// Workbench CSS theme engine is not started yet : dialogs shown before workbench
		// (workspace selection, errors) are made dark here, using last selected workspace theme
		ThemeColors.setDarkTheme(ThemeColors.isDarkThemeBeforeStartup(ChooseWorkspaceData.getInstance().getSelection()));
		ThemeColors.setWindowsNativeTheme(ThemeColors.isDarkTheme());
		Listener darkShellListener = new Listener() {
			@Override
			public void handleEvent(Event event) {
				if(event.widget instanceof Shell) ThemeColors.applyDarkColors((Shell) event.widget);
			}
		};
		if(ThemeColors.isDarkTheme()) display.addFilter(SWT.Show, darkShellListener);
		
		boolean workspaceOK = false;
		String workspace = "";
		while(!workspaceOK) {
			workspaceOK = true;
			ChooseWorkspaceData chooseWorkspaceData = ChooseWorkspaceData.getInstance();
			workspace = chooseWorkspaceData.getSelection();
			if(workspace == null || workspace.equals("")) chooseWorkspaceData.setShowDialog(true);
			if(chooseWorkspaceData.getShowDialog()) {
				ChooseWorkspaceDialog chooseWorkspaceDialog = new ChooseWorkspaceDialog(chooseWorkspaceData);
				int response = chooseWorkspaceDialog.open();
				chooseWorkspaceData.save();
				if(response == Window.CANCEL) return IApplication.EXIT_OK;
				workspace = chooseWorkspaceData.getSelection();
			} 
			
			if(workspace == null || workspace.equals("")) {
				MessageDialog.openError(display.getActiveShell(), DocometreMessages.Error, DocometreMessages.WorkspaceNotSpecified);
				Activator.logInfoMessage(DocometreMessages.WorkspaceNotSpecified, DocometreApplication.class);
				workspaceOK = false;
			}
			
			File workspaceLocker = new File(workspace + File.separator + ".metadata" + File.separator +"workspace.locker");
			if(workspaceLocker.exists()) {
				String message = NLS.bind(DocometreMessages.WorkspaceAlreadyUsed, workspace);
				MessageDialog.openError(display.getActiveShell(), DocometreMessages.Error, message);
				Activator.logErrorMessage(message);
				workspaceOK = false;
			}
		}
		
		File metadataFolder = new File(workspace + File.separator + ".metadata" + File.separator);
		if(!metadataFolder.exists()) {
			if(!metadataFolder.mkdirs()) {
				MessageDialog.openError(display.getActiveShell(), DocometreMessages.Error,  DocometreMessages.UnableCreateMetadataFolder);
				return EXIT_ERROR;
			}
		}
		
		File workspaceLocker = new File(workspace + File.separator + ".metadata" + File.separator +"workspace.locker");
		if(!workspaceLocker.createNewFile()) MessageDialog.openError(display.getActiveShell(), DocometreMessages.Error,  DocometreMessages.UnableCreateLockerFile);
		
		Location instanceLocation = Platform.getInstanceLocation();
		instanceLocation.release();
		File workspaceFile = new File(workspace);
		URL workspaceURL = workspaceFile.toURI().toURL();
		if(!instanceLocation.set(workspaceURL, true)) {
			MessageDialog.openError(display.getActiveShell(), DocometreMessages.Error,  DocometreMessages.UnableToSetWorkspaceLocation);
			return EXIT_ERROR;
		}
		WORKSPACE_PATH = workspace;
		display.removeFilter(SWT.Show, darkShellListener);
		ThemeColors.removePersistedThemeColors();
		ThemeColors.setDarkTheme(ThemeColors.isDarkThemeAtStartup());
		ThemeColors.setWindowsNativeTheme(ThemeColors.isDarkTheme());
		ThemeColors.setHelpTheme();
		ThemeColors.setConsoleTextColor(ThemeColors.isDarkTheme());
		// Startup timings and watchdog (stopped at the end of postStartup, see ApplicationWorkbenchAdvisor)
		StartupWatchdog.start();
		try {
			int returnCode = PlatformUI.createAndRunWorkbench(display, new ApplicationWorkbenchAdvisor());
			Activator.logInfoMessage("createAndRunWorkbench return code : " + returnCode, getClass());
			if (returnCode == PlatformUI.RETURN_RESTART) {
				// macOS : the restart of the native launcher may fail silently (application closed
				// and not started again, especially after a p2 update) : DOCoMETRe is relaunched
				// through LaunchServices (open -n) once this instance has ended, with the chosen
				// language (see MacOSRelauncher)
				if(MacOSRelauncher.scheduleRelaunch(Languages.getRelaunchProgramArguments(Languages.getPreferredLanguage()))) {
					// Relaunch data set by the workbench (p2 update) or by the appearance preferences : not used
					System.clearProperty(IApplicationContext.EXIT_DATA_PROPERTY);
					return IApplication.EXIT_OK;
				}
				// Relaunch is requested by appearance preferences to apply chosen language
				return Languages.isRelaunchRequested() ? IApplication.EXIT_RELAUNCH : IApplication.EXIT_RESTART;
			} else
				return IApplication.EXIT_OK;
		} finally {
			// Startup failed or interrupted (no effect if startup has ended normally)
			StartupWatchdog.stop("Workbench closed before the end of startup"); //$NON-NLS-1$
			display.dispose();
		}

	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see org.eclipse.equinox.app.IApplication#stop()
	 */
	public void stop() {
//		Location instanceLocation = Platform.getInstanceLocation();
//		instanceLocation.release();
		if (!PlatformUI.isWorkbenchRunning())
			return;
		final IWorkbench workbench = PlatformUI.getWorkbench();
		final Display display = workbench.getDisplay();
		display.syncExec(new Runnable() {
			public void run() {
				if (!display.isDisposed())
					workbench.close();
			}
		});
	}
	
	public static Color getColor(Byte index) {
		if(index < 0) index = 0;
		index = (byte) (index % CurveStyles.PALETTE.length);
		Color color = JFaceResources.getColorRegistry().get(index.toString());
		return color;
	}
	
	public static Color getColor(String colorName) {
		// Colors used for syntax highlighting may be redefined by theme (see plugin.xml and css/docometre-dark.css)
		RGB themeRGB = ThemeColors.getRGB(ThemeColors.SYNTAX_COLOR_PREFIX + colorName + "_COLOR", null);
		if(themeRGB != null) return getColor(themeRGB);
		return JFaceResources.getColorRegistry().get(colorName);
	}
	
	public static Color getColor(RGB rgb) {
		Color color = JFaceResources.getColorRegistry().get(rgb.toString());
		if(color == null) {
			JFaceResources.getColorRegistry().put(rgb.toString(), rgb);
			color = JFaceResources.getColorRegistry().get(rgb.toString());
		}
		return color;
	}
	
	public static Font getFont(String fontName, int fontSize) {
		String fontNameWithSize = fontName + "_" + fontSize;
		if(!JFaceResources.getFontRegistry().hasValueFor(fontNameWithSize)) {
			Font font = JFaceResources.getFontRegistry().get(fontName);
		    Font newFont = new Font(font.getDevice(), font.getFontData()[0].getName(), fontSize, font.getFontData()[0].getStyle());
		    JFaceResources.getFontRegistry().put(fontNameWithSize, newFont.getFontData());
		}
		return JFaceResources.getFontRegistry().get(fontNameWithSize);
	}

	public static Font getFont(String fontName) {
		int fontSize = Activator.getDefault().getPreferenceStore().getInt(GeneralPreferenceConstants.EDITORS_FONT_SIZE);
		return getFont(fontName, fontSize);
	}
	
}
