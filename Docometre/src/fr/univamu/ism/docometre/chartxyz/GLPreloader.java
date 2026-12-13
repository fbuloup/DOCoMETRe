package fr.univamu.ism.docometre.chartxyz;

import org.eclipse.swt.widgets.Display;

import com.jogamp.opengl.GLProfile;

import fr.univamu.ism.docometre.Activator;

/**
 * Loading of JOGL at the start of the application, so that the first chart of the
 * "SWT + OpenGL v2" library is shown without delay. The first call to JOGL
 * ({@link GLProfile#get(String)}, see {@link GLHost}) initializes it: loading of
 * its native libraries and of those of the graphics driver, search of the available
 * OpenGL profiles. This takes a few seconds, which are spent here at startup instead.
 * <p>
 * The initialization is done once ({@link GLProfile#initSingleton()} is idempotent and
 * synchronized): a chart created while it is in progress waits for its end.
 * <ul>
 * <li>Windows, Linux (SWT GLCanvas): in a background thread, started a few seconds after
 * the end of the startup ({@link #startAfterStartup(Display)}). While the workbench window
 * is created, the initialization (search of the pixel formats of the graphics driver, in
 * native code) slows down the creation of the native windows of the user interface thread,
 * and conversely: startups of several tens of seconds, even of several minutes, were
 * observed on Windows. The user interface is not blocked.</li>
 * <li>macOS (NEWT): in the calling thread, which must be the user interface thread
 * (main thread), during the startup (splash screen still displayed). JOGL runs some of
 * its macOS operations in the main thread and waits for them: in a background thread,
 * the initialization could wait for the user interface thread while this one waits
 * for the initialization (chart created meanwhile).</li>
 * </ul>
 * The loading at startup can be disabled with the virtual machine argument
 * <code>-Ddocometre.glpreload=false</code> (DOCoMETRe.ini): JOGL is then initialized
 * when the first chart is shown.
 */
public final class GLPreloader {

    public static final String THREAD_NAME = "OpenGL v2 charts library loading";
    
    /*
     * System property : "false" disables the loading at startup
     */
    public static final String ENABLED_PROPERTY = "docometre.glpreload";
    
    /*
     * Delay between the end of the startup and the loading (Windows, Linux), in ms
     */
    public static final int START_DELAY = 2000;

    private static boolean started;

    private GLPreloader() {
    }
    
    /**
     * @return false if the loading at startup is disabled (-Ddocometre.glpreload=false)
     */
    public static boolean isEnabled() {
        return !"false".equalsIgnoreCase(System.getProperty(ENABLED_PROPERTY, "true").trim());
    }
    
    /**
     * @return true if the initialization must be done in the user interface thread (macOS),
     * that is during the startup (see {@link #start()}), false if it is done in a background
     * thread, after the startup (see {@link #startAfterStartup(Display)})
     */
    public static boolean isInUserInterfaceThread() {
        return GLToolkit.platformDefault() == GLToolkit.NEWT;
    }

    /**
     * Starts the initialization of JOGL (only the first time): in a background thread
     * on Windows and Linux, in the calling thread (user interface thread) on macOS.
     * Nothing is done if the loading at startup is disabled.
     */
    public static synchronized void start() {
        if (started) return;
        started = true;
        if (!isEnabled()) {
            Activator.logInfoMessage("OpenGL v2 charts library not loaded at startup (-D" + ENABLED_PROPERTY + "=false) : it will be loaded when the first chart is shown", GLPreloader.class);
            return;
        }
        if (isInUserInterfaceThread()) {
            initialize();
            return;
        }
        Thread thread = new Thread(GLPreloader::initialize, THREAD_NAME);
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }
    
    /**
     * Windows, Linux : starts the initialization of JOGL in a background thread,
     * {@link #START_DELAY} ms after the end of the startup (to be called at the end of
     * postStartup, in the user interface thread)
     */
    public static void startAfterStartup(Display display) {
        if (display == null || display.isDisposed()) return;
        display.timerExec(START_DELAY, () -> {
            if (!display.isDisposed()) start();
        });
    }

    /*
     * Initializes JOGL and its GL2 profile, used by the charts. An error is only logged:
     * it will occur again, and be reported, when a chart is created.
     */
    private static void initialize() {
        long start = System.currentTimeMillis();
        try {
            GLProfile.initSingleton();
            GLProfile.get(GLProfile.GL2);
            Activator.logInfoMessageInLogFileOnly("OpenGL v2 charts library loaded in " + (System.currentTimeMillis() - start) + " ms", GLPreloader.class);
        } catch (Throwable throwable) {
            Activator.logErrorMessage("OpenGL v2 charts library could not be loaded at startup : " + throwable);
        }
    }
}
