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
 *  - Frank Buloup - frank.buloup@univ-amu.fr - initial API and implementation [10/12/2026]
 ******************************************************************************/
package fr.univamu.ism.docometre;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.LockInfo;
import java.lang.management.ManagementFactory;
import java.lang.management.MonitorInfo;
import java.lang.management.OperatingSystemMXBean;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.lang.reflect.Method;

/*
 * Diagnosis of slow startups. Messages are written in the log file (.metadata/.log) only, not in the
 * messages view nor in the console (see Activator.isLogFileOnly).
 * <ul>
 * <li>Timings : the steps of the startup (application start, workbench advisor and window advisor
 * methods, parts opened...) are recorded with {@link #mark(String)} and logged in a single message
 * at the end of the startup (end of postStartup, see {@link #stop()}).</li>
 * <li>Watchdog : from the creation of the workbench ({@link #start()}), if the startup is not finished
 * after 20 s, a report is logged as a warning every 20 s (at most 30 reports) : last step reached,
 * CPU loads (process and system), stack of the user interface thread (and of the owner of the lock
 * it waits for, if any), stack of the OpenGL v2 charts library loading thread and, in the first
 * report only, stacks of all the threads.</li>
 * </ul>
 */
public final class StartupWatchdog {
	
	private static final long FIRST_REPORT_DELAY = 20000; // ms
	private static final long REPORT_PERIOD = 20000; // ms
	private static final int MAX_REPORTS = 30;
	private static final int MAX_DEPTH = 200;
	private static final int OTHER_THREADS_MAX_DEPTH = 20;
	private static final String COM_SUN_OS_MXBEAN = "com.sun.management.OperatingSystemMXBean"; //$NON-NLS-1$
	
	private static final long jvmStartTime = getJVMStartTime();
	private static final StringBuilder timings = new StringBuilder();
	private static long previousMarkTime = -1;
	private static String lastStep = ""; //$NON-NLS-1$
	private static long lastStepTime;
	private static long workbenchCreationTime = -1;
	private static boolean ended;
	
	private static Thread uiThread;
	private static Thread watchdogThread;
	
	// Watchdog thread only
	private static long previousReportTime;
	private static long previousUIThreadCPUTime = -1;
	private static long previousProcessCPUTime = -1;
	
	private StartupWatchdog() {
	}
	
	private static long getJVMStartTime() {
		try {
			return ManagementFactory.getRuntimeMXBean().getStartTime();
		} catch (Throwable throwable) {
			return System.currentTimeMillis();
		}
	}
	
	/*
	 * Records a step of the startup (ignored once the startup is ended)
	 */
	public static synchronized void mark(String step) {
		if(ended) return;
		long now = System.currentTimeMillis();
		long delta = previousMarkTime < 0 ? 0 : now - previousMarkTime;
		timings.append(String.format("%9d | %+8d | %s%n", now - jvmStartTime, delta, step)); //$NON-NLS-1$
		previousMarkTime = now;
		lastStep = step;
		lastStepTime = now;
	}
	
	public static synchronized boolean isRunning() {
		return !ended;
	}
	
	/*
	 * Called in the user interface thread just before the creation of the workbench :
	 * starts the watchdog
	 */
	public static synchronized void start() {
		if(ended || watchdogThread != null) return;
		mark("Workbench creation (workspace selected)"); //$NON-NLS-1$
		workbenchCreationTime = System.currentTimeMillis();
		uiThread = Thread.currentThread();
		previousReportTime = workbenchCreationTime;
		// First values : the next ones are differences with these
		previousUIThreadCPUTime = getThreadCPUTime(uiThread);
		previousProcessCPUTime = (long) getOSValue("getProcessCpuTime"); //$NON-NLS-1$
		getOSValue("getProcessCpuLoad"); //$NON-NLS-1$
		watchdogThread = new Thread(StartupWatchdog::watch, "Startup watchdog"); //$NON-NLS-1$
		watchdogThread.setDaemon(true);
		watchdogThread.start();
	}
	
	/*
	 * End of startup (end of postStartup) : stops the watchdog and logs the timings
	 */
	public static void stop() {
		stop("End of startup (postStartup end)"); //$NON-NLS-1$
	}
	
	/*
	 * Stops the watchdog and logs the timings (only once)
	 */
	public static void stop(String step) {
		String message;
		synchronized (StartupWatchdog.class) {
			if(ended) return;
			mark(step);
			ended = true;
			if(watchdogThread != null) watchdogThread.interrupt();
			StringBuilder builder = new StringBuilder("Startup timings (ms since JVM start | ms since previous step | step) :\n"); //$NON-NLS-1$
			builder.append(timings);
			if(workbenchCreationTime > 0) builder.append("Startup duration from workbench creation : " + (previousMarkTime - workbenchCreationTime) + " ms"); //$NON-NLS-1$ //$NON-NLS-2$
			message = builder.toString();
		}
		Activator.logInfoMessageInLogFileOnly(message, StartupWatchdog.class);
	}
	
	private static void watch() {
		long nextReportTime = workbenchCreationTime + FIRST_REPORT_DELAY;
		int reportsNumber = 0;
		try {
			while(isRunning() && reportsNumber < MAX_REPORTS) {
				long waitTime = nextReportTime - System.currentTimeMillis();
				if(waitTime > 0) {
					Thread.sleep(waitTime);
					continue;
				}
				if(!isRunning()) break;
				report(reportsNumber == 0);
				reportsNumber++;
				nextReportTime += REPORT_PERIOD;
			}
		} catch (InterruptedException e) {
			// Startup ended
		} catch (Throwable throwable) {
			Activator.logWarningMessageInLogFileOnly("Startup watchdog error : " + throwable, StartupWatchdog.class); //$NON-NLS-1$
		}
	}
	
	private static void report(boolean allThreads) {
		long now = System.currentTimeMillis();
		long elapsed = Math.max(1, now - previousReportTime);
		StringBuilder report = new StringBuilder();
		String step;
		long stepTime;
		synchronized (StartupWatchdog.class) {
			step = lastStep;
			stepTime = lastStepTime;
		}
		report.append("Startup not finished " + (now - workbenchCreationTime) + " ms after workbench creation (" + (now - jvmStartTime) + " ms after JVM start)\n"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
		report.append("Last step : " + step + " (" + (now - stepTime) + " ms ago)\n"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
		
		// CPU : process (average over the period) and system (recent)
		int processors = Runtime.getRuntime().availableProcessors();
		long processCPUTime = (long) getOSValue("getProcessCpuTime"); //$NON-NLS-1$
		String processLoad = "?"; //$NON-NLS-1$
		if(processCPUTime > 0 && previousProcessCPUTime > 0) processLoad = String.format("%.1f %%", 100.0 * (processCPUTime - previousProcessCPUTime) / 1e6 / elapsed / processors); //$NON-NLS-1$
		previousProcessCPUTime = processCPUTime;
		double systemLoad = getOSValue("getCpuLoad"); //$NON-NLS-1$
		report.append("CPU load since previous report - process : " + processLoad + " ; system (recent) : " + (systemLoad >= 0 ? String.format("%.1f %%", 100 * systemLoad) : "?") + " ; processors : " + processors + "\n"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$
		
		// Memory and garbage collections
		Runtime runtime = Runtime.getRuntime();
		long gcCount = 0, gcTime = 0;
		try {
			for (GarbageCollectorMXBean gcBean : ManagementFactory.getGarbageCollectorMXBeans()) {
				gcCount += Math.max(0, gcBean.getCollectionCount());
				gcTime += Math.max(0, gcBean.getCollectionTime());
			}
		} catch (Throwable throwable) {
			// Not available
		}
		report.append("Memory used : " + (runtime.totalMemory() - runtime.freeMemory()) / 1048576 + " MB / max " + runtime.maxMemory() / 1048576 + " MB ; garbage collections : " + gcCount + " (" + gcTime + " ms in total)\n"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$
		
		ThreadMXBean threadMXBean = ManagementFactory.getThreadMXBean();
		
		// User interface thread
		long uiThreadCPUTime = getThreadCPUTime(uiThread);
		String uiCPU = "?"; //$NON-NLS-1$
		if(uiThreadCPUTime >= 0 && previousUIThreadCPUTime >= 0) uiCPU = (uiThreadCPUTime - previousUIThreadCPUTime) / 1000000 + " ms"; //$NON-NLS-1$
		previousUIThreadCPUTime = uiThreadCPUTime;
		report.append("\nUser interface thread - CPU time since previous report : " + uiCPU + " for " + elapsed + " ms (low : the thread waits, for a lock, a file, the network...)\n"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
		ThreadInfo uiThreadInfo = getThreadInfo(threadMXBean, uiThread.threadId());
		appendThreadInfo(report, uiThreadInfo, MAX_DEPTH);
		if(uiThreadInfo != null && uiThreadInfo.getLockOwnerId() >= 0) {
			report.append("\nOwner of the lock the user interface thread waits for :\n"); //$NON-NLS-1$
			appendThreadInfo(report, getThreadInfo(threadMXBean, uiThreadInfo.getLockOwnerId()), MAX_DEPTH);
		}
		
		// OpenGL v2 charts library loading thread
		ThreadInfo[] threadInfos = null;
		try {
			threadInfos = threadMXBean.dumpAllThreads(threadMXBean.isObjectMonitorUsageSupported(), threadMXBean.isSynchronizerUsageSupported());
		} catch (Throwable throwable) {
			report.append("\nThreads dump not available : " + throwable + "\n"); //$NON-NLS-1$ //$NON-NLS-2$
		}
		if(threadInfos != null) {
			for (ThreadInfo threadInfo : threadInfos) {
				if(threadInfo == null || !fr.univamu.ism.docometre.chartxyz.GLPreloader.THREAD_NAME.equals(threadInfo.getThreadName())) continue;
				if(uiThreadInfo != null && uiThreadInfo.getLockOwnerId() == threadInfo.getThreadId()) report.append("\nOpenGL v2 charts library loading thread : owner of the lock above\n"); //$NON-NLS-1$
				else {
					report.append("\nOpenGL v2 charts library loading thread :\n"); //$NON-NLS-1$
					appendThreadInfo(report, threadInfo, MAX_DEPTH);
				}
			}
			if(allThreads) {
				report.append("\nAll threads (" + threadInfos.length + ") :\n"); //$NON-NLS-1$ //$NON-NLS-2$
				for (ThreadInfo threadInfo : threadInfos) {
					if(threadInfo == null || threadInfo.getThreadId() == uiThread.threadId()) continue;
					appendThreadInfo(report, threadInfo, OTHER_THREADS_MAX_DEPTH);
				}
			}
		}
		previousReportTime = now;
		Activator.logWarningMessageInLogFileOnly(report.toString(), StartupWatchdog.class);
	}
	
	private static ThreadInfo getThreadInfo(ThreadMXBean threadMXBean, long threadId) {
		try {
			ThreadInfo[] threadInfos = threadMXBean.getThreadInfo(new long[] {threadId}, threadMXBean.isObjectMonitorUsageSupported(), threadMXBean.isSynchronizerUsageSupported());
			return threadInfos.length > 0 ? threadInfos[0] : null;
		} catch (Throwable throwable) {
			try {
				return threadMXBean.getThreadInfo(threadId, MAX_DEPTH);
			} catch (Throwable throwable2) {
				return null;
			}
		}
	}
	
	/*
	 * Thread name, state, lock waited for and stack (ThreadInfo.toString() is limited to 8 frames)
	 */
	private static void appendThreadInfo(StringBuilder builder, ThreadInfo threadInfo, int maxDepth) {
		if(threadInfo == null) {
			builder.append("  (thread not available)\n"); //$NON-NLS-1$
			return;
		}
		builder.append("\"" + threadInfo.getThreadName() + "\" " + threadInfo.getThreadState()); //$NON-NLS-1$ //$NON-NLS-2$
		if(threadInfo.getLockName() != null) builder.append(" on " + threadInfo.getLockName()); //$NON-NLS-1$
		if(threadInfo.getLockOwnerName() != null) builder.append(" owned by \"" + threadInfo.getLockOwnerName() + "\""); //$NON-NLS-1$ //$NON-NLS-2$
		if(threadInfo.isInNative()) builder.append(" (in native)"); //$NON-NLS-1$
		builder.append(" - blocked " + threadInfo.getBlockedCount() + " times, waited " + threadInfo.getWaitedCount() + " times\n"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
		StackTraceElement[] stackTrace = threadInfo.getStackTrace();
		MonitorInfo[] lockedMonitors = threadInfo.getLockedMonitors();
		int depth = Math.min(stackTrace.length, maxDepth);
		for (int i = 0; i < depth; i++) {
			builder.append("    at " + stackTrace[i] + "\n"); //$NON-NLS-1$ //$NON-NLS-2$
			if(lockedMonitors != null) {
				for (MonitorInfo monitorInfo : lockedMonitors) {
					if(monitorInfo.getLockedStackDepth() == i) builder.append("      - locked " + monitorInfo + "\n"); //$NON-NLS-1$ //$NON-NLS-2$
				}
			}
		}
		if(stackTrace.length > depth) builder.append("    ... " + (stackTrace.length - depth) + " more\n"); //$NON-NLS-1$ //$NON-NLS-2$
		LockInfo[] lockedSynchronizers = threadInfo.getLockedSynchronizers();
		if(lockedSynchronizers != null) {
			for (LockInfo lockInfo : lockedSynchronizers) builder.append("    - owns synchronizer " + lockInfo + "\n"); //$NON-NLS-1$ //$NON-NLS-2$
		}
	}
	
	/*
	 * CPU time of a thread in ns, -1 if not available
	 */
	private static long getThreadCPUTime(Thread thread) {
		try {
			ThreadMXBean threadMXBean = ManagementFactory.getThreadMXBean();
			if(!threadMXBean.isThreadCpuTimeSupported()) return -1;
			if(!threadMXBean.isThreadCpuTimeEnabled()) threadMXBean.setThreadCpuTimeEnabled(true);
			return threadMXBean.getThreadCpuTime(thread.threadId());
		} catch (Throwable throwable) {
			return -1;
		}
	}
	
	/*
	 * Value of a method of com.sun.management.OperatingSystemMXBean (getCpuLoad, getProcessCpuLoad,
	 * getProcessCpuTime...), NaN if not available. Called through the public interface (exported by
	 * the jdk.management module) found by reflection : no dependency on com.sun.management package.
	 */
	private static double getOSValue(String methodName) {
		try {
			OperatingSystemMXBean osMXBean = ManagementFactory.getOperatingSystemMXBean();
			Class<?> osInterface = findInterface(osMXBean.getClass());
			if(osInterface == null) return Double.NaN;
			Method method = osInterface.getMethod(methodName);
			Object value = method.invoke(osMXBean);
			return value instanceof Number ? ((Number) value).doubleValue() : Double.NaN;
		} catch (Throwable throwable) {
			return Double.NaN;
		}
	}
	
	private static Class<?> findInterface(Class<?> type) {
		if(type == null) return null;
		if(type.isInterface() && COM_SUN_OS_MXBEAN.equals(type.getName())) return type;
		for (Class<?> superInterface : type.getInterfaces()) {
			Class<?> found = findInterface(superInterface);
			if(found != null) return found;
		}
		return findInterface(type.getSuperclass());
	}
	
}
