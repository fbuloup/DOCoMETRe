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
 * Paths of resources properties (e.g. DACQ configurations libraries path) pointing into the DOCoMETRe installation.
 * 
 * Such paths depend on the computer and on the DOCoMETRe version (Libraries plug-in folder name contains its version) :
 * they are stored relative to a variable so that experiments can be exported and imported on another computer, or opened
 * with another version of DOCoMETRe. A property is concerned if {@link Property#isPortablePath()} returns true :
 * {@link AbstractElement} then stores its value with {@link #toPortable(String)} and returns it with {@link #resolve(String)}.
 * 
 * Values stored as absolute paths by previous versions (e.g. "C:\...\plugins\Libraries_1.0.0.xxx\includes\ADWinIncludeFiles")
 * are resolved against the Libraries plug-in of the running installation.
 */
public final class PortablePaths {
	
	/**
	 * Variable for "includes" folder of the Libraries plug-in of the running DOCoMETRe installation
	 */
	public static final String LIBRARIES_VARIABLE = "${DOCOMETRE_LIBRARIES}";
	
	/*
	 * Absolute path into Libraries plug-in of any installation : <folder>/Libraries[_<version>]/includes[/<relative path>]
	 * (Libraries project folder when DOCoMETRe is launched from Eclipse IDE)
	 */
	private static final Pattern LIBRARIES_ABSOLUTE_PATH_PATTERN = Pattern.compile("^.*[/\\\\]Libraries(?:_[^/\\\\]*)?[/\\\\]includes(?:[/\\\\]+(.*?))?[/\\\\]*$");
	
	private static String librariesRoot;
	
	private PortablePaths() {
	}
	
	/**
	 * Return absolute path of "includes" folder of Libraries plug-in of the running installation,
	 * null if it can't be found
	 */
	public static synchronized String getLibrariesRoot() {
		if(librariesRoot == null) {
			Bundle bundle = Platform.getBundle("Libraries");
			if(bundle == null) return null;
			Optional<File> bundleFile = FileLocator.getBundleFileLocation(bundle);
			if(bundleFile.isEmpty()) return null;
			librariesRoot = new File(bundleFile.get(), "includes").getAbsolutePath();
		}
		return librariesRoot;
	}
	
	/**
	 * Return value to store for this path : path into the running installation is
	 * made relative to its variable, other paths are returned unchanged
	 */
	public static String toPortable(String path) {
		return toPortable(path, getLibrariesRoot());
	}
	
	/**
	 * Return absolute path for this stored value : variable is replaced by its
	 * location in the running installation, absolute path into Libraries plug-in of
	 * another installation is moved to the running one
	 */
	public static String resolve(String value) {
		return resolve(value, getLibrariesRoot());
	}
	
	static String toPortable(String path, String librariesRoot) {
		if(path == null || librariesRoot == null || path.startsWith(LIBRARIES_VARIABLE)) return path;
		String root = normalize(librariesRoot);
		String normalizedPath = normalize(path);
		boolean ignoreCase = File.separatorChar == '\\';
		if(normalizedPath.length() == root.length() && normalizedPath.regionMatches(ignoreCase, 0, root, 0, root.length())) 
			return LIBRARIES_VARIABLE;
		if(normalizedPath.length() > root.length() && normalizedPath.charAt(root.length()) == '/' && normalizedPath.regionMatches(ignoreCase, 0, root, 0, root.length()))
			return LIBRARIES_VARIABLE + normalizedPath.substring(root.length());
		return path;
	}
	
	static String resolve(String value, String librariesRoot) {
		if(value == null || librariesRoot == null) return value;
		if(value.equals(LIBRARIES_VARIABLE)) return librariesRoot;
		if(value.startsWith(LIBRARIES_VARIABLE + "/")) return toOSPath(librariesRoot, value.substring(LIBRARIES_VARIABLE.length() + 1));
		// Absolute path stored by a previous version : into Libraries plug-in of another installation (other computer or version)
		Matcher matcher = LIBRARIES_ABSOLUTE_PATH_PATTERN.matcher(value);
		if(matcher.matches()) {
			String relativePath = matcher.group(1) == null ? "" : matcher.group(1);
			String resolvedPath = relativePath.isEmpty() ? librariesRoot : toOSPath(librariesRoot, relativePath);
			if(new File(resolvedPath).exists()) return resolvedPath;
		}
		return value;
	}
	
	private static String normalize(String path) {
		String normalizedPath = path.replace('\\', '/');
		while(normalizedPath.length() > 1 && normalizedPath.endsWith("/")) normalizedPath = normalizedPath.substring(0, normalizedPath.length() - 1);
		return normalizedPath;
	}
	
	private static String toOSPath(String root, String relativePath) {
		String path = root;
		for (String segment : relativePath.split("[/\\\\]+")) {
			if(!segment.isEmpty()) path = path + File.separator + segment;
		}
		return path;
	}
	
}
