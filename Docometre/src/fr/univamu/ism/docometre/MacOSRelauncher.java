package fr.univamu.ism.docometre;

import java.io.File;
import java.io.IOException;
import java.lang.ProcessBuilder.Redirect;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.core.runtime.Platform;
import org.eclipse.osgi.util.NLS;

/**
 * Launch of DOCoMETRe through LaunchServices on macOS ({@code open -n -a Docometre.app}).
 *
 * On macOS, the relaunch done by the native launcher (exit codes EXIT_RESTART and
 * EXIT_RELAUNCH : fork then execv of the launcher executable) may fail silently :
 * the application closes and does not start again, in particular after a p2 update
 * (see Eclipse bug 563821 "Eclipse SDK doesn't restart after update on Mac"). The
 * application is then relaunched as from the Finder, with the open command, once the
 * current instance has ended (the new instance would otherwise find the workspace
 * still locked).
 */
public final class MacOSRelauncher {

	// Absolute path of the launcher executable (.../Docometre.app/Contents/MacOS/Docometre)
	private static final String PROP_LAUNCHER = "eclipse.launcher"; //$NON-NLS-1$
	private static final String APP_SUFFIX = ".app"; //$NON-NLS-1$
	private static final String OPEN = "/usr/bin/open"; //$NON-NLS-1$

	// Maximum wait for the end of the current instance, in seconds : beyond, the relaunch is abandoned
	private static final int MAX_WAIT_SECONDS = 120;

	/*
	 * Waits for the end of the process $1, then opens a new instance of the application $2
	 * with the remaining arguments as program arguments. The values are passed as positional
	 * parameters : no quoting problem with paths containing spaces.
	 */
	private static final String RELAUNCH_SCRIPT =
			"pid=$1; app=$2; shift 2; n=0; " + //$NON-NLS-1$
			"while kill -0 \"$pid\" 2>/dev/null; do " + //$NON-NLS-1$
			"n=$((n+1)); if [ $n -gt " + (MAX_WAIT_SECONDS * 5) + " ]; then exit 1; fi; sleep 0.2; " + //$NON-NLS-1$ //$NON-NLS-2$
			"done; " + //$NON-NLS-1$
			"if [ $# -gt 0 ]; then exec " + OPEN + " -n -a \"$app\" --args \"$@\"; " + //$NON-NLS-1$ //$NON-NLS-2$
			"else exec " + OPEN + " -n -a \"$app\"; fi"; //$NON-NLS-1$ //$NON-NLS-2$

	private MacOSRelauncher() {
	}

	public static boolean isMacOS() {
		return Platform.OS_MACOSX.equals(Platform.getOS());
	}

	/**
	 * Application bundle (Docometre.app) containing the running launcher, found from the
	 * launcher path (eclipse.launcher property) or, if not available, from the working
	 * directory (Docometre.app/Contents/MacOS). Returns null if not found (e.g. when
	 * launched from Eclipse IDE).
	 */
	public static File getApplicationBundle() {
		File bundle = findApplicationBundle(System.getProperty(PROP_LAUNCHER));
		if(bundle == null) bundle = findApplicationBundle(System.getProperty("user.dir")); //$NON-NLS-1$
		return bundle;
	}

	private static File findApplicationBundle(String path) {
		if(path == null || path.isEmpty()) return null;
		File file = new File(path).getAbsoluteFile();
		while(file != null) {
			if(file.getName().endsWith(APP_SUFFIX) && file.isDirectory()) return file;
			file = file.getParentFile();
		}
		return null;
	}

	/**
	 * macOS only : relaunches DOCoMETRe with the open command once this instance has ended.
	 * The caller must then end the application normally (IApplication.EXIT_OK).
	 *
	 * @param programArguments program arguments of the new instance (e.g. -nl fr), may be empty
	 * @return true if the relaunch is scheduled, false otherwise (not macOS, launched from
	 *         Eclipse IDE, application bundle not found, command failure) : the caller then
	 *         uses the relaunch of the native launcher
	 */
	public static boolean scheduleRelaunch(List<String> programArguments) {
		if(!isMacOS() || Platform.inDevelopmentMode()) return false;
		// Only when started by the native launcher of the application bundle
		if(System.getProperty(PROP_LAUNCHER) == null) return false;
		File bundle = getApplicationBundle();
		if(bundle == null) {
			Activator.logErrorMessage(NLS.bind(DocometreMessages.CantLaunchNewDocometreInstance, System.getProperty(PROP_LAUNCHER)));
			return false;
		}

		List<String> command = new ArrayList<>();
		command.add("/bin/sh"); //$NON-NLS-1$
		command.add("-c"); //$NON-NLS-1$
		command.add(RELAUNCH_SCRIPT);
		command.add("sh"); // $0 //$NON-NLS-1$
		command.add(Long.toString(ProcessHandle.current().pid()));
		command.add(bundle.getAbsolutePath());
		if(programArguments != null) command.addAll(programArguments);

		StringBuilder openCommand = new StringBuilder(OPEN + " -n -a " + bundle.getAbsolutePath()); //$NON-NLS-1$
		if(programArguments != null && !programArguments.isEmpty()) {
			openCommand.append(" --args"); //$NON-NLS-1$
			for (String argument : programArguments) openCommand.append(' ').append(argument);
		}
		Activator.logInfoMessage(NLS.bind(DocometreMessages.LaunchNewDocometreInstance, openCommand), MacOSRelauncher.class);

		try {
			// Detached from this process : no pipe to this JVM, which ends before the relaunch
			ProcessBuilder processBuilder = new ProcessBuilder(command);
			processBuilder.redirectInput(Redirect.from(new File("/dev/null"))); //$NON-NLS-1$
			processBuilder.redirectOutput(Redirect.DISCARD);
			processBuilder.redirectError(Redirect.DISCARD);
			processBuilder.start();
			return true;
		} catch (IOException | RuntimeException e) {
			Activator.logErrorMessageWithCause(e);
			return false;
		}
	}

}
