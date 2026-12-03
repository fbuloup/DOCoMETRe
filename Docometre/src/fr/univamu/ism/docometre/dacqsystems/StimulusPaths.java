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
 *  - Frank Buloup - frank.buloup@univ-amu.fr - initial API and implementation [03/12/2026]
 ******************************************************************************/
package fr.univamu.ism.docometre.dacqsystems;

import java.io.File;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.IPath;

/**
 * Makes the paths of stimulus files (see StimulusFunction) independent of the location of the workspace
 * and of the name of the experiment, so that an exported experiment can be imported elsewhere (other
 * workspace, other machine, other name) with its stimulus files.
 * 
 * <ul>
 * <li>A file of the experiment of the process is stored relatively to {@link #EXPERIMENT_VARIABLE}
 * (e.g. "${DOCOMETRE_EXPERIMENT}/Stimuli/ramp.samples")</li>
 * <li>A file of another experiment of the workspace is stored relatively to {@link #WORKSPACE_VARIABLE}
 * (e.g. "${DOCOMETRE_WORKSPACE}/OtherExperiment/Stimuli/ramp.samples")</li>
 * <li>Any other file is stored with its absolute path</li>
 * </ul>
 * Stored paths are resolved as absolute paths of the running workspace when they are read.
 */
public final class StimulusPaths {
	
	public static final String EXPERIMENT_VARIABLE = "${DOCOMETRE_EXPERIMENT}";
	public static final String WORKSPACE_VARIABLE = "${DOCOMETRE_WORKSPACE}";
	
	private StimulusPaths() {
	}
	
	/**
	 * @return the experiment (project) of this resource (e.g. a process file), null if none
	 */
	public static IProject getExperiment(IResource resource) {
		return resource == null ? null : resource.getProject();
	}
	
	/**
	 * Converts the absolute path of a stimulus file to its portable form, to be stored in a process of this experiment
	 */
	public static String toPortable(String path, IProject experiment) {
		return toPortable(path, getLocation(experiment), getWorkspaceLocation());
	}
	
	/**
	 * Converts a stored path of a stimulus file (portable form or absolute path) to an absolute path of this workspace
	 */
	public static String resolve(String path, IProject experiment) {
		return resolve(path, getLocation(experiment), getWorkspaceLocation());
	}
	
	private static String getLocation(IProject experiment) {
		if(experiment == null) return null;
		IPath location = experiment.getLocation();
		return location == null ? null : location.toOSString();
	}
	
	private static String getWorkspaceLocation() {
		try {
			IPath location = ResourcesPlugin.getWorkspace().getRoot().getLocation();
			return location == null ? null : location.toOSString();
		} catch (RuntimeException | LinkageError e) {
			// No workspace (unit tests)
			return null;
		}
	}
	
	/*
	 * Separators normalized to "/", without trailing separator
	 */
	private static String normalize(String path) {
		String normalizedPath = path.trim().replace('\\', '/');
		if(normalizedPath.length() > 1) normalizedPath = normalizedPath.replaceAll("/+$", "");
		return normalizedPath;
	}
	
	/*
	 * Path of this file relatively to this folder ("/..."), null if it is not inside this folder
	 */
	private static String getRelativePath(String normalizedPath, String folder) {
		if(folder == null || folder.isBlank()) return null;
		String root = normalize(folder);
		boolean ignoreCase = File.separatorChar == '\\';
		if(normalizedPath.length() <= root.length() + 1) return null;
		if(!normalizedPath.regionMatches(ignoreCase, 0, root, 0, root.length())) return null;
		String relativePath = normalizedPath.substring(root.length());
		return relativePath.startsWith("/") ? relativePath : null;
	}
	
	static String toPortable(String path, String experimentRoot, String workspaceRoot) {
		if(path == null || path.isBlank()) return path;
		String normalizedPath = normalize(path);
		if(normalizedPath.startsWith(EXPERIMENT_VARIABLE) || normalizedPath.startsWith(WORKSPACE_VARIABLE)) return normalizedPath;
		String relativePath = getRelativePath(normalizedPath, experimentRoot);
		if(relativePath != null) return EXPERIMENT_VARIABLE + relativePath;
		relativePath = getRelativePath(normalizedPath, workspaceRoot);
		if(relativePath != null) return WORKSPACE_VARIABLE + relativePath;
		return path;
	}
	
	static String resolve(String path, String experimentRoot, String workspaceRoot) {
		if(path == null || path.isBlank()) return path;
		String normalizedPath = normalize(path);
		String root = null;
		String relativePath = null;
		if(normalizedPath.startsWith(EXPERIMENT_VARIABLE)) {
			root = experimentRoot;
			relativePath = normalizedPath.substring(EXPERIMENT_VARIABLE.length());
		} else if(normalizedPath.startsWith(WORKSPACE_VARIABLE)) {
			root = workspaceRoot;
			relativePath = normalizedPath.substring(WORKSPACE_VARIABLE.length());
		}
		// Absolute path, or variable which can't be resolved (no experiment or no workspace)
		if(root == null || root.isBlank()) return path;
		File file = new File(root.trim());
		for (String segment : relativePath.split("/")) {
			if(!segment.isEmpty()) file = new File(file, segment);
		}
		return file.getPath();
	}
	
}
