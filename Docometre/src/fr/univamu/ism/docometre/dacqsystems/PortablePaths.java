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
 *  - Frank Buloup - frank.buloup@univ-amu.fr - initial API and implementation [02/12/2026]
 ******************************************************************************/
package fr.univamu.ism.docometre.dacqsystems;

import java.io.File;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.core.runtime.FileLocator;
import org.eclipse.core.runtime.Platform;
import org.osgi.framework.Bundle;

/**
 * Makes paths stored in models (DACQ configurations...) independent of the machine on which they have been saved.
 * 
 * Paths inside the "includes" folder of the "Libraries" bundle depend on the installation folder of DOCoMETRe,
 * on the OS and on the version of the bundle (e.g. "C:\Program Files\DOCoMETRe\plugins\Libraries_1.0.0.202612011234\includes\ADWinIncludeFiles").
 * They are stored relatively to the variable {@link #LIBRARIES_VARIABLE} (e.g. "${DOCOMETRE_LIBRARIES}/ADWinIncludeFiles")
 * and resolved against the "includes" folder of the running installation when they are read.
 * 
 * Absolute paths saved by previous versions, possibly on another machine, are recognized and resolved the same way.
 * Any other path (a folder chosen by the user outside the installation) is kept as is.
 */
public final class PortablePaths {
	
	public static final String LIBRARIES_VARIABLE = "${DOCOMETRE_LIBRARIES}";
	
	/*
	 * "includes" folder of any installation of the Libraries bundle : ".../plugins/Libraries_<version>/includes"
	 * in an installed product, ".../Libraries/includes" in development mode. Separators are normalized to "/" before matching.
	 */
	private static final Pattern LIBRARIES_INCLUDES_FOLDER = Pattern.compile("^.*/Libraries(_[^/]+)?/includes(?=/|$)");
	
	private static String librariesRoot;
	
	private PortablePaths() {
	}
	
	/**
	 * @return the absolute path of the "includes" folder of the Libraries bundle of the running installation,
	 * or null if it cannot be found (e.g. outside an OSGi framework)
	 */
	public static String getLibrariesRoot() {
		if(librariesRoot == null) {
			try {
				Bundle bundle = Platform.getBundle("Libraries");
				if(bundle != null) {
					Optional<File> location = FileLocator.getBundleFileLocation(bundle);
					if(location.isPresent()) librariesRoot = new File(location.get().getAbsoluteFile(), "includes").getPath();
				}
			} catch (RuntimeException | LinkageError e) {
				// No OSGi framework (unit tests) : paths are kept as they are
			}
		}
		return librariesRoot;
	}
	
	/**
	 * Converts a path to its portable form, to be stored in a model.
	 */
	public static String toPortable(String path) {
		return toPortable(path, getLibrariesRoot());
	}
	
	/**
	 * Converts a stored path (portable form or absolute path saved by a previous version) to an absolute path of this machine.
	 */
	public static String resolve(String path) {
		return resolve(path, getLibrariesRoot());
	}
	
	static String toPortable(String path, String librariesRoot) {
		if(path == null || path.isBlank()) return path;
		// Separators normalized to "/", without trailing separator
		String normalizedPath = path.trim().replace('\\', '/');
		if(normalizedPath.length() > 1) normalizedPath = normalizedPath.replaceAll("/+$", "");
		if(normalizedPath.startsWith(LIBRARIES_VARIABLE)) return normalizedPath;
		// Path inside the libraries of the running installation
		if(librariesRoot != null && !librariesRoot.isBlank()) {
			String root = librariesRoot.trim().replace('\\', '/').replaceAll("/+$", "");
			boolean ignoreCase = File.separatorChar == '\\';
			if(normalizedPath.length() >= root.length() && normalizedPath.regionMatches(ignoreCase, 0, root, 0, root.length())) {
				String relativePath = normalizedPath.substring(root.length());
				if(relativePath.isEmpty() || relativePath.startsWith("/")) return LIBRARIES_VARIABLE + relativePath;
			}
		}
		// Path inside the libraries of another installation : other machine, other OS or previous version
		Matcher matcher = LIBRARIES_INCLUDES_FOLDER.matcher(normalizedPath);
		if(matcher.find()) return LIBRARIES_VARIABLE + normalizedPath.substring(matcher.end());
		// User specific path
		return path;
	}
	
	static String resolve(String path, String librariesRoot) {
		if(path == null || librariesRoot == null || librariesRoot.isBlank()) return path;
		String portablePath = toPortable(path, librariesRoot);
		if(!portablePath.startsWith(LIBRARIES_VARIABLE)) return path;
		File file = new File(librariesRoot.trim());
		for (String segment : portablePath.substring(LIBRARIES_VARIABLE.length()).split("/")) {
			if(!segment.isEmpty()) file = new File(file, segment);
		}
		return file.getPath();
	}

}
