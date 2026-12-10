package fr.univamu.ism.docometre.views;

import java.util.ArrayList;

import org.eclipse.core.runtime.ILogListener;
import org.eclipse.core.runtime.IStatus;

import fr.univamu.ism.docometre.Activator;

public class CachedLogger implements ILogListener {
	
	private ArrayList<IStatus> cachedLog = new ArrayList<>();
	
	private static CachedLogger cachedLogger = new CachedLogger();
	
	public static CachedLogger getInstance() {
		if(cachedLogger == null) cachedLogger = new CachedLogger();
		return cachedLogger;
	}
	
	private CachedLogger() {
	}

	@Override
	public synchronized void logging(IStatus status, String plugin) { // may be called from any thread (e.g. Python output)
		if(Activator.isLogFileOnly(status)) return;
		cachedLog.add(status);
	}
	
	public synchronized IStatus get() {
		if(cachedLog.size() == 0) return null;
		IStatus status = cachedLog.get(0);
		cachedLog.remove(0);
		return status;
	}

}
