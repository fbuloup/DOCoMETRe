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
 *  - Frank Buloup - frank.buloup@univ-amu.fr - initial API and implementation [09/12/2026]
 ******************************************************************************/
package fr.univamu.ism.docometre;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import org.eclipse.core.resources.IContainer;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.Path;
import org.eclipse.osgi.util.NLS;

/**
 * Sessions order file (sessions.order) of subjects in the workspace : order of the sessions run when a
 * subject is run, creation of the file, and its update when a session is renamed or deleted.
 * The file is found by its name in the subject folder, whatever its type property (file created outside
 * DOCoMETRe, copied subject...). See {@link SessionsOrderFile} for its format.
 */
public final class SessionsOrder {
	
	private SessionsOrder() {
	}
	
	/**
	 * @param subject a subject
	 * @return the sessions order file of this subject (it may not exist)
	 */
	public static IFile getFile(IContainer subject) {
		return subject.getFile(new Path(SessionsOrderFile.NAME));
	}
	
	/**
	 * @param resource a resource
	 * @return true if this resource is a file named sessions.order in a subject
	 */
	public static boolean isSessionsOrderFile(IResource resource) {
		if(!(resource instanceof IFile)) return false;
		if(!SessionsOrderFile.NAME.equals(resource.getName())) return false;
		return resource.getParent() != null && ResourceType.isSubject(resource.getParent());
	}
	
	/**
	 * @param subject a subject
	 * @return true if the sessions order file of this subject exists on disk (it may not be known by
	 * the workspace yet, if it has been created outside DOCoMETRe)
	 */
	public static boolean exists(IContainer subject) {
		IPath location = getFile(subject).getLocation();
		return location != null && Files.isRegularFile(location.toFile().toPath());
	}
	
	/**
	 * @param subject a subject
	 * @return the sessions of this subject in the order of the Experiments view
	 */
	public static List<IFolder> getSessionsInExperimentsViewOrder(IContainer subject) {
		List<IFolder> sessions = new ArrayList<>();
		try {
			for (IResource member : subject.members()) {
				if(ResourceType.isSession(member)) sessions.add((IFolder) member);
			}
		} catch (CoreException e) {
			Activator.logErrorMessageWithCause(e);
			e.printStackTrace();
		}
		Collections.sort(sessions, (session1, session2) -> ResourceNamesComparator.INSTANCE.compare(session1.getName(), session2.getName()));
		return sessions;
	}
	
	/**
	 * Sessions to run when a subject is run : the sessions of its sessions order file, in the order of
	 * the file. A session of the file which does not exist is skipped, with a warning in the messages
	 * view. A session written several times in the file is run once, with a warning too. Without file, or if the file holds no existing session, all the sessions of the subject are
	 * run in the order of the Experiments view.
	 * @param subject a subject
	 * @param logWarnings true to log skipped and duplicate sessions and the use of the order of the
	 * Experiments view (when the subject is run), false otherwise (when the subject is selected to be run)
	 * @return the sessions to run, in the order they must be run
	 */
	public static List<IFolder> getSessionsToRun(IContainer subject, boolean logWarnings) {
		if(!exists(subject)) return getSessionsInExperimentsViewOrder(subject);
		List<IFolder> sessions = getSessionsOfFile(subject, logWarnings);
		if(sessions.isEmpty()) {
			if(logWarnings) Activator.logWarningMessage(NLS.bind(DocometreMessages.SessionsOrder_NoValidSession, getFile(subject).getFullPath().toOSString(), subject.getName()));
			return getSessionsInExperimentsViewOrder(subject);
		}
		return sessions;
	}
	
	/**
	 * @param subject a subject
	 * @return true if the sessions run when this subject is run are the ones of its sessions order file,
	 * false if they are all its sessions in the order of the Experiments view (no file, or no existing
	 * session in the file)
	 */
	public static boolean isUsedToRun(IContainer subject) {
		return exists(subject) && !getSessionsOfFile(subject, false).isEmpty();
	}
	
	/*
	 * Existing sessions of the sessions order file of a subject, in the order of the file, each one once.
	 * Empty if the file can't be read or holds no existing session.
	 */
	private static List<IFolder> getSessionsOfFile(IContainer subject, boolean logWarnings) {
		IFile file = getFile(subject);
		String filePath = file.getFullPath().toOSString();
		List<IFolder> sessions = new ArrayList<>();
		try {
			String content = SessionsOrderFile.readContent(file.getLocation().toFile().toPath());
			if(logWarnings) {
				for (Map.Entry<String, Integer> duplicate : SessionsOrderFile.getDuplicateSessionsNames(content).entrySet()) 
					Activator.logWarningMessage(NLS.bind(DocometreMessages.SessionsOrder_DuplicateSession, new Object[] {duplicate.getKey(), duplicate.getValue(), filePath}));
			}
			for (String sessionName : SessionsOrderFile.getSessionsNames(content)) {
				// A name holding a path separator would designate a resource of a session or of another folder
				IResource member = null;
				if(!sessionName.contains("/") && !sessionName.contains("\\")) member = subject.findMember(sessionName); //$NON-NLS-1$ //$NON-NLS-2$
				if(member != null && ResourceType.isSession(member)) sessions.add((IFolder) member);
				else if(logWarnings) Activator.logWarningMessage(NLS.bind(DocometreMessages.SessionsOrder_UnknownSession, sessionName, filePath));
			}
		} catch (IOException e) {
			Activator.logErrorMessageWithCause(e);
			e.printStackTrace();
		}
		return sessions;
	}
	
	/**
	 * Creates the sessions order file of a subject : a commented header followed by the sessions of the
	 * subject in the order of the Experiments view.
	 * @param subject a subject without sessions order file
	 * @return the created file
	 * @throws IOException if the file can't be written
	 * @throws CoreException if the workspace can't be updated
	 */
	public static IFile createFile(IContainer subject) throws IOException, CoreException {
		IFile file = getFile(subject);
		List<String> sessionsNames = new ArrayList<>();
		for (IFolder session : getSessionsInExperimentsViewOrder(subject)) sessionsNames.add(session.getName());
		SessionsOrderFile.writeContent(file.getLocation().toFile().toPath(), SessionsOrderFile.createContent(sessionsNames));
		file.refreshLocal(IResource.DEPTH_ZERO, null);
		ResourceProperties.setTypePersistentProperty(file, ResourceType.SESSIONS_ORDER.toString());
		return file;
	}
	
	/**
	 * Updates the sessions order file of a subject, if it exists, after a session has been renamed
	 * @param subject the subject of the renamed session
	 * @param oldName the old name of the session
	 * @param newName the new name of the session
	 */
	public static void renameSession(IResource subject, String oldName, String newName) {
		updateContent(subject, content -> SessionsOrderFile.renameSession(content, oldName, newName));
	}
	
	/**
	 * Updates the sessions order file of a subject, if it exists, after a session has been deleted
	 * @param subject the subject of the deleted session
	 * @param name the name of the deleted session
	 */
	public static void removeSession(IResource subject, String name) {
		updateContent(subject, content -> SessionsOrderFile.removeSession(content, name));
	}
	
	/*
	 * Applies a modification to the content of the sessions order file of a subject, if it exists.
	 * The file is written only if its content changes. An editor of this file reloads it.
	 */
	private static void updateContent(IResource subject, UnaryOperator<String> modification) {
		if(!(subject instanceof IContainer) || !ResourceType.isSubject(subject)) return;
		IContainer container = (IContainer) subject;
		if(!exists(container)) return;
		IFile file = getFile(container);
		try {
			java.nio.file.Path path = file.getLocation().toFile().toPath();
			String content = SessionsOrderFile.readContent(path);
			String newContent = modification.apply(content);
			if(newContent.equals(content)) return;
			SessionsOrderFile.writeContent(path, newContent);
			file.refreshLocal(IResource.DEPTH_ZERO, null);
		} catch (IOException | CoreException e) {
			Activator.logErrorMessageWithCause(e);
			e.printStackTrace();
		}
	}

}
