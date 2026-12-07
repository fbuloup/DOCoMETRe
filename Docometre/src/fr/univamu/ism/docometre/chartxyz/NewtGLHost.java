package fr.univamu.ism.docometre.chartxyz;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Canvas;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Listener;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Widget;

import com.jogamp.newt.event.KeyAdapter;
import com.jogamp.newt.event.KeyEvent;
import com.jogamp.newt.event.MouseAdapter;
import com.jogamp.newt.event.MouseEvent;
import com.jogamp.newt.event.WindowAdapter;
import com.jogamp.newt.Window;
import com.jogamp.newt.opengl.GLWindow;
import com.jogamp.opengl.GLAutoDrawable;
import com.jogamp.opengl.GLEventListener;
import com.jogamp.newt.swt.NewtCanvasSWT;
import com.jogamp.opengl.GLCapabilities;
import com.jogamp.opengl.util.FPSAnimator;

import fr.univamu.ism.docometre.Activator;

import jogamp.newt.driver.DriverUpdatePosition;

/**
 * OpenGL surface in a NEWT window embedded by NewtCanvasSWT (macOS), animated
 * by an FPSAnimator (its own thread).
 */
final class NewtGLHost extends GLHost {

	private final GLWindow glWindow;
	private final FPSAnimator animator;
	private final NewtCanvasSWT canvas;

	// Mouse state
	private int lastX, lastY;
	private boolean leftDown, rightDown;
	private int rightPressX, rightPressY;
	private boolean rightDragged; // the right button moved beyond CLICK_TOLERANCE: pan, no context menu
	

    // macOS may deliver the same key press twice (key equivalent + key down) :
    // ignore a repeated key within a short delay
    private long lastForwardedWhen = -1;
    private short lastForwardedKeyCode = 0;

    // Display filter on SWT.Show / SWT.Hide: keeps the NEWT window visibility in step
    // with the SWT canvas visibility (see syncVisibility)
    private Listener visibilityFilter;
    private Display visibilityDisplay;
    private boolean visibilitySyncPending;

    // Display filter on SWT.Move / SWT.Resize: keeps the NEWT window bounds in step
    // with the visible part of the SWT canvas in its shell (see attachBoundsTracking)
    private Listener boundsFilter;
    private boolean boundsSyncPending;
    // Delays (ms) of the syncs done again after the last Move / Resize of the canvas or of an ancestor,
    // and the runnables doing them (see attachBoundsTracking)
    private static final int[] DELAYED_SYNCS = { 150, 500, 1000, 2000 };
    private final Runnable[] delayedSyncs = new Runnable[DELAYED_SYNCS.length];

    // Focus action of the NEWT window : the NEWT window does not request the focus itself
    private Window.FocusRunnable newtFocusAction;
    // True while the SWT canvas takes the focus without the NEWT window (see requestNativeFocus)
    private boolean swtFocusOnly;
    // Display filters on SWT.DragDetect (native focus given back to the shell) and SWT.FocusIn (SWT focus
    // given to another control), see attachFocusTracking
    private Listener dragDetectFilter;
    private Listener focusInFilter;
    // Chart whose NEWT window must have the native focus : the last one given the native focus, as long
    // as no other control takes the SWT focus (see attachFocusTracking). SWT thread only.
    private static NewtGLHost nativeFocusOwner;
    // Charts of the application (SWT thread)
    private static final List<NewtGLHost> HOSTS = new ArrayList<>();

    // Visible part of the SWT canvas, covered by the NEWT window, when the canvas is partly hidden
    // by its ancestors (see setBounds); null when the whole canvas is visible
    private volatile VisiblePart visiblePart;
    // Location of the NEWT window at its last update (see setBounds)
    private NewtLocation lastNewtLocation;

    /**
     * Visible part of the SWT canvas : location in the canvas and full size of the canvas, in window
     * units (SWT points), the size of the part being the size of the NEWT window.
     */
    private record VisiblePart(int x, int y, int fullWidth, int fullHeight) {
    }

    /** Location of the NEWT window relative to the SWT canvas and in the display, in window units. */
    private record NewtLocation(int x, int y, int displayX, int displayY) {
    }

    // ---- DIAGNOSTIC TRACES (focus and location of the NEWT windows on macOS) ----
    // Disabled by default ; enabled by the JVM argument -Ddocometre.newt.trace=true. Written to the
    // standard output and to the log of the application, prefixed by [NEWT-FOCUS].
    private static final boolean TRACE = Boolean.getBoolean("docometre.newt.trace");
    private static final long TRACE_T0 = System.currentTimeMillis();
    private static final List<NewtGLHost> TRACE_HOSTS = new ArrayList<>(); // SWT thread
    private static int traceCounter;
    private static boolean traceFiltersInstalled;
    private final String traceName = "G" + (++traceCounter);
    // The next mouse move (NEWT thread) is traced
    private volatile boolean traceNextMove = true;

    private static void trace(String message) {
        if (!TRACE)
            return;
        String line = String.format("[NEWT-FOCUS] %7d [%s] %s", System.currentTimeMillis() - TRACE_T0,
                Thread.currentThread().getName(), message);
        System.out.println(line);
        if (Activator.getDefault() != null)
            Activator.logInfoMessage(line, NewtGLHost.class);
    }

    /** Trace with the focus state (SWT thread only). */
    private static void traceState(Display display, String message) {
        if (TRACE)
            trace(message + " | " + traceState(display));
    }

    private static String traceState(Display display) {
        StringBuilder newtFocus = new StringBuilder();
        for (NewtGLHost host : TRACE_HOSTS)
            newtFocus.append(host.traceName).append('=').append(host.glWindow.hasFocus() ? "F" : "-").append(' ');
        return "activeShell=" + traceShell(display.getActiveShell()) + " focusControl="
                + traceControl(display.getFocusControl()) + " keyWindow=" + traceKeyWindow(display) + " owner="
                + (nativeFocusOwner == null ? "null" : nativeFocusOwner.traceName) + " newtHasFocus=[" + newtFocus.toString().trim()
                + "] mouseButtons=" + tracePressedMouseButtons();
    }

    private static String traceShell(Shell shell) {
        if (shell == null)
            return "null";
        String text = shell.isDisposed() ? "disposed" : shell.getText();
        return "Shell(" + (text.length() > 25 ? text.substring(0, 25) : text) + ")";
    }

    private static String traceControl(Widget widget) {
        if (widget == null)
            return "null";
        if (!widget.isDisposed() && widget.getData() instanceof NewtGLHost host)
            return host.traceName;
        return widget.getClass().getSimpleName();
    }

    /** macOS key window (NSApplication.sharedApplication().keyWindow()), by reflection. */
    private static String traceKeyWindow(Display display) {
        try {
            ClassLoader loader = Display.class.getClassLoader();
            Class<?> nsApplication = Class.forName("org.eclipse.swt.internal.cocoa.NSApplication", true, loader);
            Object application = nsApplication.getMethod("sharedApplication").invoke(null);
            Object window = nsApplication.getMethod("keyWindow").invoke(application);
            if (window == null)
                return "none";
            long id = window.getClass().getField("id").getLong(window);
            for (NewtGLHost host : TRACE_HOSTS)
                if (host.glWindow.isNativeValid() && host.glWindow.getWindowHandle() == id)
                    return "NEWT:" + host.traceName;
            Field shellWindow = Shell.class.getDeclaredField("window");
            shellWindow.setAccessible(true);
            for (Shell shell : display.getShells()) {
                Object nsWindow = shellWindow.get(shell);
                if (nsWindow != null && nsWindow.getClass().getField("id").getLong(nsWindow) == id)
                    return "SWT:" + traceShell(shell);
            }
            return "other:0x" + Long.toHexString(id);
        } catch (Throwable e) {
            return "?(" + e.getClass().getSimpleName() + ")";
        }
    }

    private static String tracePressedMouseButtons() {
        try {
            Class<?> nsEvent = Class.forName("org.eclipse.swt.internal.cocoa.NSEvent", true,
                    Display.class.getClassLoader());
            Method pressed = nsEvent.getMethod("pressedMouseButtons");
            return String.valueOf(pressed.invoke(null));
        } catch (Throwable e) {
            return "?";
        }
    }

    /** Display filters tracing the activation of the shells, the SWT focus and the SWT mouse downs. */
    private static void installTraceFilters(Display display) {
        if (!TRACE || traceFiltersInstalled)
            return;
        traceFiltersInstalled = true;
        display.addFilter(SWT.Activate, e -> {
            if (e.widget instanceof Shell shell)
                traceState(e.display, "SWT Activate " + traceShell(shell));
        });
        display.addFilter(SWT.Deactivate, e -> {
            if (e.widget instanceof Shell shell)
                traceState(e.display, "SWT Deactivate " + traceShell(shell));
        });
        display.addFilter(SWT.FocusIn, e -> traceState(e.display, "SWT FocusIn " + traceControl(e.widget)));
        display.addFilter(SWT.FocusOut, e -> traceState(e.display, "SWT FocusOut " + traceControl(e.widget)));
        display.addFilter(SWT.MouseDown, e -> traceState(e.display, "SWT MouseDown " + traceControl(e.widget)));
    }

    /** Trace from the NEWT thread, then the focus state once in the SWT thread. */
    private void traceNewt(String message) {
        if (!TRACE)
            return;
        trace(traceName + " " + message + " (newtHasFocus=" + glWindow.hasFocus() + ")");
        NewtCanvasSWT swtCanvas = canvas;
        if (swtCanvas != null && !swtCanvas.isDisposed())
            swtCanvas.getDisplay().asyncExec(() -> {
                if (!swtCanvas.isDisposed())
                    traceState(swtCanvas.getDisplay(), "   after " + traceName + " " + message);
            });
    }
    // ---- END OF THE DIAGNOSTIC TRACES ----

	NewtGLHost(Composite parent, GLCapabilities capabilities, GLChartRenderer renderer) {
		glWindow = GLWindow.create(capabilities);
		SWTFocusNewtCanvas created;
		try {
			glWindow.addGLEventListener(new VisiblePartRenderer(renderer));
			attachMouseInput(renderer);
			attachNewtKeyboard(renderer);
			// Created in the SWT thread, like NewtCanvasSWT.create
			created = new SWTFocusNewtCanvas(parent, SWT.NO_BACKGROUND, glWindow);
			// Set after NewtCanvasSWT.create, which resets the focus action of the NEWT
			// window :
			// the NEWT window must not request the keyboard focus itself, it would steal
			// the
			// keyboard from SWT (shortcuts of the application, Escape to stop a trial...)
			// and,
			// on macOS, raise the application above the other ones. The focus is given to
			// the
			// SWT canvas instead (see attachKeyboardInput).
			newtFocusAction = () -> {
				NewtCanvasSWT swtCanvas = created;
				// Request made by NewtCanvasSWT when the canvas takes the SWT focus (SWT.FocusIn) :
				// nothing to do. Giving the SWT focus again later would make the focus go back and
				// forth between two charts which took it one after the other (each FocusIn
				// requesting a new SWT focus for its canvas)
				if (swtCanvas != null && !swtCanvas.isDisposed() && Display.getCurrent() == swtCanvas.getDisplay()
						&& swtCanvas.isFocusControl()) {
					trace(traceName + " NEWT focusAction called (canvas already has the SWT focus, refused, nothing)");
					return true;
				}
				trace(traceName + " NEWT focusAction called (focus request made by NEWT, refused)");
				if (swtCanvas != null && !swtCanvas.isDisposed()) {
					swtCanvas.getDisplay().asyncExec(() -> {
						if (!swtCanvas.isDisposed())
							setSWTFocus();
					});
				}
				return true; // the NEWT window shall not request the focus
			};
			glWindow.setFocusAction(newtFocusAction);
		} catch (RuntimeException | Error e) {
			glWindow.destroy(); // the native window must not outlive the failure
			throw e;
		}
		canvas = created;
		canvas.setData(this);
		HOSTS.add(this);
		TRACE_HOSTS.add(this);
		installTraceFilters(canvas.getDisplay());
		traceState(canvas.getDisplay(), traceName + " created, NEWT handle 0x" + Long.toHexString(glWindow.getWindowHandle()));
		created.setForceFocusListener(this::requestNativeFocus);
		attachKeyboardInput(renderer);
		animator = new FPSAnimator(glWindow, FPS, true);
		canvas.addListener(SWT.Dispose, e -> close());
		attachVisibilityTracking();
		attachBoundsTracking();
		attachFocusTracking();
		try {
			animator.start();
		} catch (RuntimeException | Error e) {
			close();
			throw e;
		}
	}

	/**
	 * NewtCanvasSWT whose SWT focus is not given to the NEWT window.
	 * NewtCanvasSWT#forceFocus (called by Control#setFocus) removes the focus action of
	 * the NEWT window (see the constructor of NewtGLHost) and requests the native focus
	 * for it : on macOS, the NEWT window, a child window of the shell, then becomes the
	 * key window and the shell is deactivated (Display#getActiveShell returns null).
	 * Each time the part of a chart is activated (its setFocus gives the focus to the
	 * chart), the workbench window was deactivated : among other things, its editors
	 * could not be dragged in the editor area (DnDManager does not start a drag without
	 * an active shell), and the keyboard focus left SWT when the mouse entered a chart.
	 * Here only Control#forceFocus is called, then the force focus listener, which
	 * decides whether the NEWT window takes the native focus (see requestNativeFocus).
	 */
	private static final class SWTFocusNewtCanvas extends NewtCanvasSWT {

		// Control#forceFocus, without the override of NewtCanvasSWT ; null if it is not
		// accessible (NewtCanvasSWT#forceFocus is then used)
		private static final MethodHandle CONTROL_FORCE_FOCUS = findControlForceFocus();

		private static MethodHandle findControlForceFocus() {
			try {
				// As an invokespecial from Canvas : Canvas#forceFocus or the inherited one
				MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(Canvas.class, MethodHandles.lookup());
				return lookup.findSpecial(Canvas.class, "forceFocus", MethodType.methodType(boolean.class),
						Canvas.class);
			} catch (ReflectiveOperationException | RuntimeException e) {
				if (Activator.getDefault() != null)
					Activator.logWarningMessage("The NEWT charts will take the native focus : " + e.getMessage());
				return null;
			}
		}

		// Called after each SWT focus given to the canvas
		private Runnable forceFocusListener;

		SWTFocusNewtCanvas(Composite parent, int style, Window child) {
			super(parent, style, child);
		}

		void setForceFocusListener(Runnable forceFocusListener) {
			this.forceFocusListener = forceFocusListener;
		}

		@Override
		public boolean forceFocus() {
			if (CONTROL_FORCE_FOCUS == null)
				return super.forceFocus();
			boolean focused;
			try {
				focused = (boolean) CONTROL_FORCE_FOCUS.invokeExact((Canvas) this);
			} catch (RuntimeException | Error e) {
				throw e;
			} catch (Throwable e) {
				throw new IllegalStateException(e);
			}
			if (focused && forceFocusListener != null)
				forceFocusListener.run();
			return focused;
		}
	}

	/**
	 * On macOS, the NEWT windows receive the mouse moves while the shell is the key window, but the
	 * first click on a NEWT window which is not the key window only makes it the key window (the
	 * click is not received). While a NEWT window is the key window, the shell is not active
	 * (Display#getActiveShell returns null) : DnDManager does not start the drag of an editor, the
	 * SWT focus does not follow the mouse... Therefore :
	 * <ul>
	 * <li>the shell stays the key window : the NEWT window never takes the native focus when the
	 * SWT focus is given to the canvas (see {@link #requestNativeFocus()}) nor when NEWT requests
	 * it (focus action, kept installed : see {@link #sync()});</li>
	 * <li>after a click on a chart, its NEWT window is the key window : the part of the chart is
	 * activated (SWT focus, which makes the shell the key window). The click is received, the NEWT
	 * view accepting the first mouse (see {@link #installAcceptsFirstMouse()}) ; if that is not
	 * possible, the NEWT window takes the native focus again, so that the next clicks on the chart
	 * are received. This chart is the
	 * native focus owner ({@link #nativeFocusOwner}) until another control takes the SWT focus;
	 * when another NEWT window becomes the key window, the native focus is given back to the
	 * owner, or to the shell if there is none;</li>
	 * <li>when the mouse enters another chart, the SWT focus is given to it, which makes the shell
	 * the key window again;</li>
	 * <li>the shell takes the native focus back when a drag starts in it (SWT.DragDetect,
	 * sent before the listeners of DnDManager), e.g. the drag of the tab of an editor.</li>
	 * </ul>
	 */
	private void attachFocusTracking() {
		glWindow.addWindowListener(new WindowAdapter() {
			@Override
			public void windowGainedFocus(com.jogamp.newt.event.WindowEvent e) {
				traceNextMove = true;
				traceNewt("NEWT windowGainedFocus");
				NewtCanvasSWT swtCanvas = canvas;
				if (swtCanvas == null || swtCanvas.isDisposed())
					return;
				swtCanvas.getDisplay().asyncExec(NewtGLHost.this::newtWindowFocused);
			}

			@Override
			public void windowResized(com.jogamp.newt.event.WindowEvent e) {
				// Sent by NewtCanvasSWT just after it attached the NEWT window and removed its focus
				// action (see sync)
				glWindow.setFocusAction(newtFocusAction);
			}

			@Override
			public void windowLostFocus(com.jogamp.newt.event.WindowEvent e) {
				traceNextMove = true;
				traceNewt("NEWT windowLostFocus");
			}
		});
		dragDetectFilter = e -> {
			// The shell is not active when a NEWT window is the key window (its focus state, updated
			// asynchronously by NEWT, is not used)
			if (canvas.isDisposed() || e.display.getActiveShell() != null)
				return;
			Shell shell = canvas.getShell();
			if (e.widget instanceof Control control && !control.isDisposed() && control.getShell() == shell
					&& shell.isVisible()) {
				traceState(e.display, traceName + " DragDetect on " + traceControl(e.widget) + " -> shell.setActive()");
				shell.setActive();
			}
		};
		focusInFilter = e -> {
			if (nativeFocusOwner == this && e.widget != canvas) {
				trace(traceName + " no longer owner (FocusIn " + traceControl(e.widget) + ")");
				nativeFocusOwner = null;
			}
		};
		visibilityDisplay.addFilter(SWT.DragDetect, dragDetectFilter);
		visibilityDisplay.addFilter(SWT.FocusIn, focusInFilter);
	}

	/** The NEWT window became the key window (SWT thread), see {@link #attachFocusTracking()}. */
	private void newtWindowFocused() {
		if (canvas == null || canvas.isDisposed() || !glWindow.isNativeValid() || !glWindow.hasFocus()) {
			if (canvas != null && !canvas.isDisposed())
				traceState(canvas.getDisplay(), traceName + " newtWindowFocused: ignored (no NEWT focus any more)");
			return;
		}
		if (nativeFocusOwner == this) {
			traceState(canvas.getDisplay(), traceName + " newtWindowFocused: already owner, nothing");
			return; // expected
		}
		Point cursor = canvas.toControl(canvas.getDisplay().getCursorLocation());
		if (glWindow.isVisible() && getVisiblePart().contains(cursor)) {
			// Click on the chart : its part is activated (SWT focus, which makes the shell the key
			// window)
			if (acceptsFirstMouse == Boolean.TRUE) {
				// The click is received even if the NEWT window is not the key window : the shell
				// stays the key window
				traceState(canvas.getDisplay(), traceName + " newtWindowFocused: cursor inside -> setSWTFocus");
				setSWTFocus();
				return;
			}
			// Otherwise, the NEWT window takes the native focus again, once NEWT knows it lost it, so
			// that the next clicks on the chart are received
			traceState(canvas.getDisplay(), traceName + " newtWindowFocused: cursor inside -> setSWTFocus, owner, requestNewtFocus later");
			setSWTFocus();
			nativeFocusOwner = this;
			canvas.getDisplay().asyncExec(() -> {
				if (nativeFocusOwner == this && !canvas.isDisposed() && glWindow.isNativeValid())
					requestNewtFocus();
				else
					trace(traceName + " delayed requestNewtFocus skipped (owner changed)");
			});
			return;
		}
		NewtGLHost owner = nativeFocusOwner;
		if (owner != null && !owner.canvas.isDisposed() && owner.glWindow.isNativeValid()) {
			traceState(canvas.getDisplay(), traceName + " newtWindowFocused: cursor outside -> focus back to owner " + owner.traceName);
			owner.requestNewtFocus();
		} else if (canvas.getShell().isVisible()) {
			traceState(canvas.getDisplay(), traceName + " newtWindowFocused: cursor outside, no owner -> shell.setActive()");
			canvas.getShell().setActive();
		}
	}

	/**
	 * On macOS, the first click on a window which is not the key window only makes it the key
	 * window, unless the clicked view accepts the first mouse (NSView#acceptsFirstMouse:, NO by
	 * default) : the view of the NEWT windows (NewtNSView) does not override it, the first click
	 * on a chart was lost (a zoom had to be started twice). The method is added to the class
	 * NewtNSView (Objective-C runtime, through SWT, by reflection : internal API of SWT Cocoa),
	 * once the NEWT native library is loaded. True if done, false if impossible, null if not
	 * tried yet. SWT thread only.
	 */
	private static Boolean acceptsFirstMouse;

	private static void installAcceptsFirstMouse() {
		if (acceptsFirstMouse != null)
			return;
		acceptsFirstMouse = Boolean.FALSE;
		try {
			ClassLoader loader = Display.class.getClassLoader();
			Class<?> os = Class.forName("org.eclipse.swt.internal.cocoa.OS", true, loader);
			Class<?> callbackClass = Class.forName("org.eclipse.swt.internal.Callback", true, loader);
			long viewClass = (long) os.getMethod("objc_lookUpClass", String.class).invoke(null, "NewtNSView");
			if (viewClass == 0) {
				acceptsFirstMouse = null; // NEWT native library not loaded yet
				return;
			}
			// Static method acceptsFirstMouse(long, long, long) of this class. The callback must never be
			// disposed : its native address stays the implementation of NewtNSView#acceptsFirstMouse: until
			// the end of the application (the SWT Callback is not released when it is garbage collected)
			Object callback = callbackClass.getConstructor(Object.class, String.class, int.class)
					.newInstance(NewtGLHost.class, "acceptsFirstMouse", 3);
			long address = (long) callbackClass.getMethod("getAddress").invoke(callback);
			if (address == 0)
				throw new IllegalStateException("no callback address");
			long selector = (long) os.getMethod("sel_registerName", String.class).invoke(null, "acceptsFirstMouse:");
			boolean added = (boolean) os.getMethod("class_addMethod", long.class, long.class, long.class, String.class)
					.invoke(null, viewClass, selector, address, "c@:@");
			acceptsFirstMouse = added;
			trace("acceptsFirstMouse: added to NewtNSView = " + added);
		} catch (Throwable e) {
			trace("acceptsFirstMouse: not added (" + e + ")");
			if (Activator.getDefault() != null)
				Activator.logWarningMessage("The first click on the NEWT charts will be lost : " + e);
		}
	}

	/** NewtNSView#acceptsFirstMouse: (native callback, main thread) : YES. */
	@SuppressWarnings("unused")
	private static long acceptsFirstMouse(long id, long selector, long event) {
		trace("NewtNSView acceptsFirstMouse: -> YES");
		return 1;
	}

	/**
	 * @return true if the NEWT window of a chart of shell is the key window (the shell is then not
	 *         active)
	 */
	private static boolean isNewtKeyWindowOf(Shell shell) {
		if (shell.getDisplay().getActiveShell() != null)
			return false;
		for (NewtGLHost host : HOSTS)
			if (!host.canvas.isDisposed() && host.canvas.getShell() == shell && host.glWindow.hasFocus())
				return true;
		return false;
	}

	/** Removes the display filters added by {@link #attachFocusTracking()}. */
	private void detachFocusTracking() {
		if (nativeFocusOwner == this)
			nativeFocusOwner = null;
		Display display = visibilityDisplay;
		if (display != null && !display.isDisposed()) {
			if (dragDetectFilter != null)
				display.removeFilter(SWT.DragDetect, dragDetectFilter);
			if (focusInFilter != null)
				display.removeFilter(SWT.FocusIn, focusInFilter);
		}
		dragDetectFilter = null;
		focusInFilter = null;
	}

	/**
	 * SWT focus for the canvas, without the native focus for the NEWT window (mouse
	 * entering the chart, focus requested by NEWT...).
	 */
	private void setSWTFocus() {
		traceState(canvas.getDisplay(), traceName + " setSWTFocus");
		swtFocusOnly = true;
		try {
			canvas.setFocus();
		} finally {
			swtFocusOnly = false;
		}
	}

	/**
	 * Called each time the canvas takes the SWT focus : the NEWT window does not take the native
	 * focus (see {@link #attachFocusTracking()}). Only traced for now.
	 */
	private void requestNativeFocus() {
		if (swtFocusOnly || canvas == null || canvas.isDisposed() || !glWindow.isNativeValid()
				|| !glWindow.isVisible()) {
			if (!swtFocusOnly)
				trace(traceName + " requestNativeFocus: skipped (canvas or NEWT window not valid / visible)");
			return;
		}
		// The NEWT window does not take the native focus : the shell stays the key window (the mouse
		// moves are received by all the charts, the keyboard by the SWT canvas)
		traceState(canvas.getDisplay(), traceName + " requestNativeFocus: SWT focus only");
	}

	/**
	 * Native focus for the NEWT window (nothing if NEWT considers it has it). Its focus
	 * action, which prevents it, is removed during the request (it is checked by the
	 * request itself).
	 */
	private void requestNewtFocus() {
		trace(traceName + " requestNewtFocus (newtHasFocus=" + glWindow.hasFocus() + ")");
		glWindow.setFocusAction(null);
		try {
			glWindow.requestFocus(false);
		} finally {
			glWindow.setFocusAction(newtFocusAction);
		}
	}

	/**
	 * The NEWT window is a native window placed over the SWT canvas, not a view of
	 * the SWT hierarchy : NewtCanvasSWT hides it only when the canvas itself is
	 * hidden (SWT.Show / SWT.Hide of the canvas). When an ancestor is hidden (other
	 * editor tab selected, perspective without the editor area, minimized part
	 * stack...), the canvas receives no event and the NEWT window stays visible,
	 * in front of the other parts. The NEWT window visibility is therefore
	 * synchronized with {@link Control#isVisible()} (which takes the ancestors and
	 * the shell into account) on each Show / Hide of any widget (display filter :
	 * the ancestors may change, the workbench reparents the editor area) and on
	 * each paint, resize or move of the canvas.
	 */
	private void attachVisibilityTracking() {
		Display display = canvas.getDisplay();
		visibilityDisplay = display;
		visibilityFilter = e -> {
			syncVisibility();
			// Again once the event is processed : the Show / Hide event may be sent
			// before the visibility of the widget is changed
			if (!visibilitySyncPending && !canvas.isDisposed()) {
				visibilitySyncPending = true;
				display.asyncExec(() -> {
					visibilitySyncPending = false;
					syncVisibility();
				});
			}
		};
		display.addFilter(SWT.Show, visibilityFilter);
		display.addFilter(SWT.Hide, visibilityFilter);
		Listener canvasListener = e -> syncVisibility();
		canvas.addListener(SWT.Paint, canvasListener);
		canvas.addListener(SWT.Resize, canvasListener);
		canvas.addListener(SWT.Move, canvasListener);
		display.asyncExec(this::syncVisibility);
	}

	/**
	 * Shows / hides the NEWT window according to the visibility of the SWT canvas, and
	 * places it over the visible part of the canvas (see {@link #attachBoundsTracking()}).
	 */
	private void syncVisibility() {
		sync();
	}

	/**
	 * On macOS, the NEWT window is a native child window placed over the SWT
	 * canvas at its location in the shell, computed when it is created or
	 * reconfigured. It has two defects :
	 * <ul>
	 * <li>NewtCanvasSWT updates its size when the canvas is resized, but never its
	 * location (the location of the canvas relative to its parent is always the
	 * same, unlike its location in the shell) : when an ancestor of the canvas is
	 * moved or resized (expand / collapse of a group, layout of the other widgets
	 * of a window, scrolling, sash, resize of the window...), the canvas moves in
	 * the shell without any event and the NEWT window stays at its former
	 * location, over the other widgets. JOGL only handles that case for an AWT
	 * parent (AWTParentWindowAdapter).</li>
	 * <li>being a native window, it is not clipped by the ancestors of the canvas :
	 * when the canvas is partly hidden (scrolled composite, window too small...),
	 * the whole chart is drawn over the other widgets.</li>
	 * </ul>
	 * The bounds of the NEWT window are therefore updated after each Move / Resize
	 * of the canvas or of any of its ancestors (display filter : the ancestors may
	 * change), once the layout in progress is done : the NEWT window covers only the
	 * visible part of the canvas, in which the chart is drawn with the full size of
	 * the canvas (see {@link VisiblePartRenderer}).
	 */
	private void attachBoundsTracking() {
		Display display = canvas.getDisplay();
		for (int i = 0; i < delayedSyncs.length; i++)
			delayedSyncs[i] = () -> sync(true);
		boundsFilter = e -> {
			if (canvas.isDisposed() || !isCanvasOrAncestor(e.widget))
				return;
			// Again a little later, the location of the NEWT window being computed again : NEWT computes
			// it in the display from the location of the parent (native view of the canvas), which may
			// not be up to date yet during an animation (full screen mode of macOS : the NEWT window
			// stayed below its place, by the height of the title bar of the shell, although the
			// location of the canvas in the display was right). The delays are restarted on each event.
			for (int i = 0; i < delayedSyncs.length; i++)
				display.timerExec(DELAYED_SYNCS[i], delayedSyncs[i]);
			if (boundsSyncPending)
				return;
			boundsSyncPending = true;
			display.asyncExec(() -> {
				boundsSyncPending = false;
				sync();
			});
		};
		display.addFilter(SWT.Move, boundsFilter);
		display.addFilter(SWT.Resize, boundsFilter);
	}

	/** @return true if widget is the SWT canvas or one of its ancestors */
	private boolean isCanvasOrAncestor(Widget widget) {
		if (!(widget instanceof Control))
			return false;
		for (Control control = canvas; control != null; control = control.getParent())
			if (control == widget)
				return true;
		return false;
	}

	/**
	 * Shows the NEWT window over the visible part of the SWT canvas if the canvas is
	 * visible and is not fully hidden by its ancestors, otherwise hides it.
	 */
	private void sync() {
		sync(false);
	}

	/**
	 * Same as {@link #sync()}, the location of the NEWT window being computed again by NEWT if
	 * forcePosition, even if the location of the canvas did not change.
	 */
	private void sync(boolean forcePosition) {
		if (canvas == null || canvas.isDisposed() || !glWindow.isNativeValid())
			return;
		// NewtCanvasSWT removes the focus action when it attaches the NEWT window (reparentWindow, done
		// later than the creation, at the first paint or resize of the canvas)
		glWindow.setFocusAction(newtFocusAction);
		installAcceptsFirstMouse();
		Rectangle part = canvas.isVisible() ? getVisiblePart() : new Rectangle(0, 0, 0, 0);
		boolean visible = !part.isEmpty();
		// Placed again when shown : NewtCanvasSWT may have changed it while it was hidden
		if (visible)
			setBounds(part, forcePosition || !glWindow.isVisible());
		if (glWindow.isVisible() != visible)
			glWindow.setVisible(true, visible);
	}

	/**
	 * @return the part of the SWT canvas which is not hidden by its ancestors (intersection
	 *         with their client areas, up to the shell), in the coordinates of the canvas
	 */
	private Rectangle getVisiblePart() {
		Rectangle area = canvas.getClientArea();
		Point origin = canvas.toDisplay(area.x, area.y);
		Rectangle part = new Rectangle(origin.x, origin.y, area.width, area.height);
		for (Composite parent = canvas.getParent(); parent != null && !part.isEmpty(); parent = parent.getParent()) {
			Rectangle clientArea = parent.getClientArea();
			Point location = parent.toDisplay(clientArea.x, clientArea.y);
			part = part.intersection(new Rectangle(location.x, location.y, clientArea.width, clientArea.height));
			if (parent instanceof Shell)
				break; // the parent of a dialog is another shell
		}
		if (part.isEmpty())
			return new Rectangle(0, 0, 0, 0);
		part.x -= origin.x - area.x;
		part.y -= origin.y - area.y;
		return part;
	}

	/**
	 * Places the NEWT window over part, the visible part of the SWT canvas (in its
	 * coordinates). Only the location of a child window can be updated without its parent
	 * moving (macOS) : elsewhere, the NEWT window keeps covering the whole canvas. The
	 * location is only updated if it changed, unless force.
	 */
	private void setBounds(Rectangle part, boolean force) {
		if (!(glWindow.getDelegatedWindow() instanceof DriverUpdatePosition driverUpdatePosition)) {
			visiblePart = null;
			return;
		}
		Rectangle area = canvas.getClientArea();
		boolean whole = part.x == area.x && part.y == area.y && part.width == area.width
				&& part.height == area.height;
		int x = part.x - area.x, y = part.y - area.y;
		visiblePart = whole ? null : new VisiblePart(x, y, area.width, area.height);
		// Location relative to the canvas (kept by NEWT for the next reconfigurations) and
		// in the display, then size (the size is changed at this location)
		Point location = canvas.toDisplay(part.x, part.y);
		NewtLocation newtLocation = new NewtLocation(x, y, location.x, location.y);
		if (force || !newtLocation.equals(lastNewtLocation)) {
			boolean changed = !newtLocation.equals(lastNewtLocation);
			lastNewtLocation = newtLocation;
			driverUpdatePosition.updatePosition(x, y);
			if (TRACE) {
				com.jogamp.nativewindow.util.Point newtScreen = glWindow.getLocationOnScreen(null);
				if (changed || newtScreen.getX() != location.x || newtScreen.getY() != location.y)
					trace(traceName + " NEWT window placed at " + newtLocation + (force ? " (forced)" : "")
							+ ", size " + part.width + "x" + part.height + ", NEWT computes " + newtScreen.getX()
							+ "," + newtScreen.getY());
			}
		}
		// NewtCanvasSWT gives the size of the canvas to the NEWT window when the canvas is resized
		if (glWindow.getWidth() != part.width || glWindow.getHeight() != part.height)
			glWindow.setSize(part.width, part.height);
	}

	/**
	 * Renderer drawing the chart with the full size of the SWT canvas when the NEWT
	 * window only covers its visible part (see {@link NewtGLHost#visiblePart}) : the
	 * renderer is laid out with the full size (reshape) and its viewports are shifted
	 * so that the visible part of the chart is drawn in the NEWT window, the rest being
	 * clipped (see {@link GLChartRenderer#setDrawableLocation(int, int)}).
	 */
	private final class VisiblePartRenderer implements GLEventListener {

		private final GLChartRenderer renderer;
		// Size given to the renderer at the last reshape, in pixels
		private int width = -1, height = -1;
		// A reshape of the drawable must be passed to the renderer
		private boolean reshapeRequested = true;

		VisiblePartRenderer(GLChartRenderer renderer) {
			this.renderer = renderer;
		}

		@Override
		public void init(GLAutoDrawable drawable) {
			reshapeRequested = true;
			renderer.init(drawable);
		}

		@Override
		public void dispose(GLAutoDrawable drawable) {
			renderer.dispose(drawable);
		}

		@Override
		public void reshape(GLAutoDrawable drawable, int x, int y, int width, int height) {
			// Passed to the renderer before the next frame, with the full size of the chart
			reshapeRequested = true;
		}

		@Override
		public void display(GLAutoDrawable drawable) {
			int surfaceWidth = drawable.getSurfaceWidth(), surfaceHeight = drawable.getSurfaceHeight();
			VisiblePart part = visiblePart;
			int fullWidth = surfaceWidth, fullHeight = surfaceHeight, left = 0, bottom = 0;
			if (part != null) {
				float[] scale = pixelScale();
				fullWidth = Math.max(surfaceWidth, Math.round(part.fullWidth() * scale[0]));
				fullHeight = Math.max(surfaceHeight, Math.round(part.fullHeight() * scale[1]));
				left = Math.min(Math.round(part.x() * scale[0]), fullWidth - surfaceWidth);
				// OpenGL window coordinates : origin at the bottom left
				int top = Math.min(Math.round(part.y() * scale[1]), fullHeight - surfaceHeight);
				bottom = fullHeight - surfaceHeight - top;
			}
			renderer.setDrawableLocation(left, bottom);
			if (reshapeRequested || fullWidth != width || fullHeight != height) {
				reshapeRequested = false;
				width = fullWidth;
				height = fullHeight;
				renderer.reshape(drawable, 0, 0, fullWidth, fullHeight);
			}
			// Viewport of the whole chart, for the renderers which only set it in reshape
			drawable.getGL().glViewport(-left, -bottom, fullWidth, fullHeight);
			renderer.display(drawable);
		}
	}

	/**
	 * Location of a NEWT mouse event in the whole chart : the NEWT window may cover only
	 * a part of the SWT canvas (pixels).
	 */
	private int chartX(MouseEvent e) {
		VisiblePart part = visiblePart;
		return part == null ? e.getX() : e.getX() + Math.round(part.x() * pixelScale()[0]);
	}

	private int chartY(MouseEvent e) {
		VisiblePart part = visiblePart;
		return part == null ? e.getY() : e.getY() + Math.round(part.y() * pixelScale()[1]);
	}

	/** Width of the whole chart, in pixels : the NEWT window may cover only a part of the SWT canvas. */
	private int chartWidth() {
		VisiblePart part = visiblePart;
		int surfaceWidth = glWindow.getSurfaceWidth();
		return part == null ? surfaceWidth : Math.max(surfaceWidth, Math.round(part.fullWidth() * pixelScale()[0]));
	}

	/** Height of the whole chart, in pixels : the NEWT window may cover only a part of the SWT canvas. */
	private int chartHeight() {
		VisiblePart part = visiblePart;
		int surfaceHeight = glWindow.getSurfaceHeight();
		return part == null ? surfaceHeight : Math.max(surfaceHeight, Math.round(part.fullHeight() * pixelScale()[1]));
	}

	/** Removes the display filter added by {@link #attachVisibilityTracking()}. */
	private void detachVisibilityTracking() {
		Listener filter = visibilityFilter;
		visibilityFilter = null;
		if (filter == null)
			return;
		Display display = visibilityDisplay;
		if (display != null && !display.isDisposed()) {
			display.removeFilter(SWT.Show, filter);
			display.removeFilter(SWT.Hide, filter);
		}
	}

	/** Removes the display filter added by {@link #attachBoundsTracking()}. */
	private void detachBoundsTracking() {
		Display timerDisplay = visibilityDisplay;
		if (timerDisplay != null && !timerDisplay.isDisposed())
			for (Runnable delayedSync : delayedSyncs)
				if (delayedSync != null)
					timerDisplay.timerExec(-1, delayedSync);
		Listener filter = boundsFilter;
		boundsFilter = null;
		if (filter == null)
			return;
		Display display = visibilityDisplay;
		if (display != null && !display.isDisposed()) {
			display.removeFilter(SWT.Move, filter);
			display.removeFilter(SWT.Resize, filter);
		}
	}

	/**
	 * Connects the NEWT mouse events to the renderer commands. The NEWT window
	 * covers the SWT canvas (z-order), so the mouse events are received by NEWT :
	 * they are kept there and processed in the OpenGL thread.
	 */
	private void attachMouseInput(ChartInteraction interaction) {
		glWindow.addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				traceNextMove = true;
				traceNewt("NEWT mousePressed button " + e.getButton());
				lastX = e.getX();
				lastY = e.getY();
				if (e.getButton() == MouseEvent.BUTTON1)
					leftDown = true;
				if (e.getButton() == MouseEvent.BUTTON3) {
					rightDown = true;
					rightPressX = e.getX();
					rightPressY = e.getY();
					rightDragged = false;
				}
				int button = toButton(e), x = chartX(e), y = chartY(e), w = chartWidth(), h = chartHeight();
				// Like the drag, in the OpenGL thread: press, drag and release are processed
				// there in order
				int modifiers = modifiers(e);
				if (button != 0)
					glWindow.invoke(false, d -> {
						interaction.press(button, modifiers, x, y, w, h);
						return true;
					});
			}

			@Override
			public void mouseEntered(MouseEvent e) {
				// Keyboard focus as soon as the mouse enters the chart (several charts per
				// window),
				// on the SWT canvas (not on the NEWT window), only if our window is active so
				// as
				// not to steal the focus from another window or a dialog
				NewtCanvasSWT swtCanvas = canvas;
				if (swtCanvas == null || swtCanvas.isDisposed())
					return;
				traceNextMove = true;
				trace(traceName + " NEWT mouseEntered (newtHasFocus=" + glWindow.hasFocus() + ")");
				swtCanvas.getDisplay().asyncExec(() -> {
					if (swtCanvas.isDisposed())
						return;
					if (glWindow.hasFocus()) {
						// Key window since a click on this chart : it keeps it (its clicks are received)
						traceState(swtCanvas.getDisplay(), traceName + " mouseEntered: NEWT window already key, nothing");
					} else if (swtCanvas.getShell() == swtCanvas.getDisplay().getActiveShell()
							|| isNewtKeyWindowOf(swtCanvas.getShell())) {
						// Not the native focus (see attachFocusTracking) : the shell becomes the key
						// window again if the NEWT window of another chart was
						setSWTFocus();
					} else
						traceState(swtCanvas.getDisplay(), traceName + " mouseEntered: no SWT focus (shell not active)");
				});
			}

			@Override
			public void mouseExited(MouseEvent e) {
				traceNextMove = true;
				trace(traceName + " NEWT mouseExited (newtHasFocus=" + glWindow.hasFocus() + ")");
				glWindow.invoke(false, d -> {
					interaction.exit();
					return true;
				});
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				traceNextMove = true;
				traceNewt("NEWT mouseReleased button " + e.getButton());
				if (e.getButton() == MouseEvent.BUTTON1)
					leftDown = false;
				if (e.getButton() == MouseEvent.BUTTON3)
					rightDown = false;
				int button = toButton(e), x = chartX(e), y = chartY(e), w = chartWidth(), h = chartHeight();
				if (button != 0)
					glWindow.invoke(false, d -> {
						interaction.release(button, x, y, w, h);
						return true;
					});
				// Right click without drag: context menu, opened in the SWT thread
				if (button == ChartInteraction.RIGHT_BUTTON && !rightDragged && !leftDown)
					showContextMenu(x, y);
			}

			@Override
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() != 2)
					return;
				int button = toButton(e), x = chartX(e), y = chartY(e), w = chartWidth(), h = chartHeight();
				int modifiers = modifiers(e);
				if (button != 0)
					glWindow.invoke(false, d -> {
						interaction.doubleClick(button, modifiers, x, y, w, h);
						return true;
					});
			}

			@Override
			public void mouseDragged(MouseEvent e) {
				if (traceNextMove) {
					traceNextMove = false;
					trace(traceName + " NEWT first mouseDragged (newtHasFocus=" + glWindow.hasFocus() + ")");
				}
				float[] scale = pixelScale();
				int dx = (int) ((e.getX() - lastX) / scale[0]);
				int dy = (int) ((e.getY() - lastY) / scale[1]);
				lastX = e.getX();
				lastY = e.getY();
				if (rightDown && (Math.abs(e.getX() - rightPressX) / scale[0] > CLICK_TOLERANCE
						|| Math.abs(e.getY() - rightPressY) / scale[1] > CLICK_TOLERANCE)) {
					rightDragged = true;
				}
				int button = leftDown ? ChartInteraction.LEFT_BUTTON : rightDown ? ChartInteraction.RIGHT_BUTTON : 0;
				if (button != 0) {
					int x = chartX(e), y = chartY(e), w = chartWidth(), h = chartHeight();
					// run in the OpenGL thread at the beginning of the next frame: no concurrent
					// access to the renderer
					glWindow.invoke(false, d -> {
						interaction.dragTo(button, x, y, dx, dy, w, h, ChartInteraction.InputScale.NEWT);
						return true;
					});
				}
			}

			@Override
			public void mouseMoved(MouseEvent e) {
				if (traceNextMove) {
					traceNextMove = false;
					trace(traceName + " NEWT first mouseMoved (newtHasFocus=" + glWindow.hasFocus() + ")");
				}
				lastX = e.getX();
				lastY = e.getY();
				int x = chartX(e), y = chartY(e), w = chartWidth(), h = chartHeight();
				glWindow.invoke(false, d -> {
					interaction.move(x, y, w, h);
					return true;
				});
			}

			@Override
			public void mouseWheelMoved(MouseEvent e) {
				float amount = e.getRotation()[1];
				glWindow.invoke(false, d -> {
					interaction.wheel(amount, ChartInteraction.InputScale.NEWT);
					return true;
				});
			}
		});
	}

	/**
	 * Connects the SWT keyboard events of the canvas to the renderer commands, like
	 * {@link SWTGLHost} : when the SWT canvas has the keyboard focus (before the
	 * NEWT window takes it, see below), the key events are received by the SWT
	 * canvas.
	 */
	private void attachKeyboardInput(ChartInteraction interaction) {
		// Context menu with the keyboard (menu key, Shift + F10), opened at the mouse
		// position if it is over the chart, otherwise at its center (with the mouse,
		// the menu is opened by the NEWT mouse listener, see mouseReleased)
		canvas.addListener(SWT.MenuDetect, e -> {
			if (!hasContextMenuHandler())
				return; // menu of the SWT component, if the application gave one
			e.doit = false;
			if (e.detail != SWT.MENU_KEYBOARD)
				return;
			Point size = canvas.getSize();
			Point mouse = canvas.toControl(canvas.getDisplay().getCursorLocation());
			boolean inside = mouse.x >= 0 && mouse.y >= 0 && mouse.x < size.x && mouse.y < size.y;
			if (inside)
				requestContextMenu(mouse.x, mouse.y);
			else
				requestContextMenu(size.x / 2, size.y / 2);
		});

		// Tab: passed to the renderer if it uses it (cursor on several curves),
		// instead of moving the focus to the next component
		// The arrow keys stay in the chart (pan) instead of moving the focus
		canvas.addListener(SWT.Traverse, e -> {
			if ((e.detail == SWT.TRAVERSE_TAB_NEXT || e.detail == SWT.TRAVERSE_TAB_PREVIOUS)
					&& interaction.usesTabKey()) {
				e.doit = false; // the key then arrives as KeyDown
			}
			if (e.detail == SWT.TRAVERSE_ARROW_NEXT || e.detail == SWT.TRAVERSE_ARROW_PREVIOUS) {
				e.doit = false;
			}
		});

		// Escape and Backspace arrive as the ESCAPE and BACKSPACE characters
		canvas.addListener(SWT.KeyDown, e -> {
			if (isShortcutModifier(e.stateMask))
				return; // shortcut of the application, not a chart command
			char arrow = toArrow(e.keyCode);
			if (arrow != 0) {
				interaction.keyPressed(arrow);
			} else if (e.character == SWT.TAB) {
				interaction
						.keyPressed((e.stateMask & SWT.SHIFT) != 0 ? ChartInteraction.BACK_TAB : ChartInteraction.TAB);
			} else {
				interaction.keyPressed(Character.toLowerCase(e.character));
			}
		});
	}

	/**
	 * Connects the NEWT key events to the renderer commands, and forwards them to
	 * SWT. On macOS, the NEWT window is a native child window that takes the
	 * keyboard focus when the chart is clicked, whatever
	 * {@code Window#setFocusAction} says (it only intercepts the focus requests
	 * made by NEWT itself) : the key events are then received by NEWT, not by SWT.
	 */
	private void attachNewtKeyboard(ChartInteraction interaction) {
		glWindow.addKeyListener(new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent e) {
				// Shortcut of the application (Cmd+Shift+F...) : only forwarded to SWT, not
				// passed to the renderer
				if (!isShortcutModifier(toSWTStateMask(e))) {
					char key = toKey(e);
					glWindow.invoke(false, d -> {
						interaction.keyPressed(key);
						return true;
					});
				}
				// Forward to SWT the keys typed while the NEWT window has the keyboard focus,
				// so that the shortcuts of the application (Escape to stop a trial, F9...) keep
				// working : posted as a KeyUp event, they are received by the display filters
				// (like a key typed in any SWT control), without triggering the KeyDown
				// listener of the canvas (no double delivery to the renderer)
				if (!e.isAutoRepeat())
					forwardKeyUpToSWT(e);
			}
		});
	}

	/**
	 * Forwards a NEWT key event to the application key listeners (see
	 * {@link GLHost#addApplicationKeyListener(Listener)}), as an SWT KeyUp event,
	 * in the SWT thread : the NEWT window has the keyboard focus, so the display
	 * filters of the application do not see the key.
	 */
    private void forwardKeyUpToSWT(KeyEvent e) {
        short keyCode = e.getKeyCode();
        long when = e.getWhen();
        if (keyCode == lastForwardedKeyCode && when - lastForwardedWhen < 250) return;
        lastForwardedKeyCode = keyCode;
        lastForwardedWhen = when;
        NewtCanvasSWT swtCanvas = canvas;
        if (swtCanvas == null || swtCanvas.isDisposed()) return;
        Event event = new Event();
        event.type = SWT.KeyUp;
        event.display = swtCanvas.getDisplay();
        event.widget = swtCanvas;
        event.keyCode = toSWTKeyCode(e);
        event.character = toSWTCharacter(e);
        event.stateMask = toSWTStateMask(e);
        GLHost.notifyApplicationKeyListeners(event);
    }

	/** NEWT key code (same as the AWT virtual keys) -> SWT key code. */
	private static int toSWTKeyCode(KeyEvent e) {
		short keyCode = e.getKeyCode();
		if (keyCode == KeyEvent.VK_ESCAPE)
			return SWT.ESC;
		if (keyCode == KeyEvent.VK_F9)
			return SWT.F9;
		if (keyCode == KeyEvent.VK_F11)
			return SWT.F11;
		if (keyCode == KeyEvent.VK_PAUSE)
			return SWT.PAUSE;
		if (keyCode == KeyEvent.VK_ENTER)
			return SWT.CR;
		if (keyCode == KeyEvent.VK_BACK_SPACE)
			return SWT.BS;
		if (keyCode == KeyEvent.VK_TAB)
			return SWT.TAB;
		if (keyCode >= 'A' && keyCode <= 'Z')
			return Character.toLowerCase(keyCode);
		return keyCode;
	}

	/**
	 * Character of a NEWT key event -> character of an SWT key event (lower case).
	 */
	private static char toSWTCharacter(KeyEvent e) {
		if (e.isPrintableKey())
			return Character.toLowerCase(e.getKeyChar());
		if (e.getKeyCode() == KeyEvent.VK_ESCAPE)
			return SWT.ESC;
		if (e.getKeyCode() == KeyEvent.VK_ENTER)
			return SWT.CR;
		if (e.getKeyCode() == KeyEvent.VK_TAB)
			return SWT.TAB;
		if (e.getKeyCode() == KeyEvent.VK_BACK_SPACE)
			return SWT.BS;
		return 0;
	}

	/** Modifier keys of a NEWT key event -> SWT state mask (Command on macOS). */
	private static int toSWTStateMask(KeyEvent e) {
		int mask = 0;
		if (e.isShiftDown())
			mask |= SWT.SHIFT;
		if (e.isControlDown())
			mask |= SWT.CTRL;
		if (e.isMetaDown())
			mask |= SWT.COMMAND;
		if (e.isAltDown())
			mask |= SWT.ALT;
		return mask;
	}

	/**
	 * Character passed to the renderer: Escape, Backspace, Tab and the arrows by
	 * their code, the others in lower case.
	 */
	private static char toKey(KeyEvent e) {
		if (e.getKeyCode() == KeyEvent.VK_LEFT)
			return ChartInteraction.ARROW_LEFT;
		if (e.getKeyCode() == KeyEvent.VK_RIGHT)
			return ChartInteraction.ARROW_RIGHT;
		if (e.getKeyCode() == KeyEvent.VK_UP)
			return ChartInteraction.ARROW_UP;
		if (e.getKeyCode() == KeyEvent.VK_DOWN)
			return ChartInteraction.ARROW_DOWN;
		if (e.getKeyCode() == KeyEvent.VK_ESCAPE)
			return ChartInteraction.ESCAPE;
		if (e.getKeyCode() == KeyEvent.VK_BACK_SPACE)
			return ChartInteraction.BACKSPACE;
		if (e.getKeyCode() == KeyEvent.VK_TAB)
			return e.isShiftDown() ? ChartInteraction.BACK_TAB : ChartInteraction.TAB;
		return Character.toLowerCase(e.getKeyChar());
	}

	/**
	 * SWT key code of an arrow key -> ChartInteraction.ARROW_..., 0 for the other
	 * keys.
	 */
	private static char toArrow(int keyCode) {
		switch (keyCode) {
		case SWT.ARROW_LEFT:
			return ChartInteraction.ARROW_LEFT;
		case SWT.ARROW_RIGHT:
			return ChartInteraction.ARROW_RIGHT;
		case SWT.ARROW_UP:
			return ChartInteraction.ARROW_UP;
		case SWT.ARROW_DOWN:
			return ChartInteraction.ARROW_DOWN;
		default:
			return 0;
		}
	}

	/** Requests the context menu at (x, y) (pixels), in the SWT thread. */
	private void showContextMenu(int x, int y) {
		NewtCanvasSWT swtCanvas = canvas;
		if (!hasContextMenuHandler() || swtCanvas == null || swtCanvas.isDisposed())
			return;
		float[] scale = pixelScale();
		int componentX = (int) (x / scale[0]), componentY = (int) (y / scale[1]);
		swtCanvas.getDisplay().asyncExec(() -> requestContextMenu(componentX, componentY));
	}

	/**
	 * Pixel scale of the surface, read at each use: it follows the window when it
	 * moves to a screen of another density.
	 */
	private float[] pixelScale() {
		return glWindow.getCurrentSurfaceScale(new float[2]);
	}

	/**
	 * NEWT button -> {@link ChartInteraction#LEFT_BUTTON} /
	 * {@link ChartInteraction#RIGHT_BUTTON}, 0 for the others.
	 */
	private static int toButton(MouseEvent e) {
		if (e.getButton() == MouseEvent.BUTTON1)
			return ChartInteraction.LEFT_BUTTON;
		if (e.getButton() == MouseEvent.BUTTON3)
			return ChartInteraction.RIGHT_BUTTON;
		return 0;
	}

	/** Modifier keys of a NEWT mouse event: Ctrl, or Command on macOS. */
	private static int modifiers(MouseEvent e) {
		return (e.isControlDown() || e.isMetaDown()) ? ChartInteraction.CTRL : 0;
	}

	@Override
	public Control getControl() {
		return canvas;
	}

	@Override
	public void stopAnimation() {
		animator.stop();
	}

	@Override
	public void startAnimation() {
		animator.start();
	}

	@Override
	protected void destroy() {
		HOSTS.remove(this);
		TRACE_HOSTS.remove(this);
		trace(traceName + " destroyed");
		detachVisibilityTracking();
		detachBoundsTracking();
		detachFocusTracking();
		animator.stop();
		if (!canvas.isDisposed())
			canvas.dispose();
		glWindow.destroy();
	}
}