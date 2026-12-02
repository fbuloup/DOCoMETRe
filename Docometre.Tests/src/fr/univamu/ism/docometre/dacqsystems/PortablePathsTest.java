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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Paths into DOCoMETRe installation stored relative to it (DACQ configurations libraries path)
 */
public class PortablePathsTest {
	
	private static final String VARIABLE = PortablePaths.LIBRARIES_VARIABLE;
	
	@TempDir
	Path installation;
	
	private String root;
	
	@BeforeEach
	void createLibraries() throws Exception {
		Path includes = installation.resolve("includes");
		Files.createDirectories(includes.resolve("ADWinIncludeFiles"));
		Files.createDirectories(includes.resolve("ArduinoUnoFunctions"));
		root = includes.toString();
	}
	
	private String inRoot(String folder) {
		return root + File.separator + folder;
	}
	
	@Test
	void pathIntoInstallationIsStoredRelativeToIt() {
		assertEquals(VARIABLE + "/ADWinIncludeFiles", PortablePaths.toPortable(inRoot("ADWinIncludeFiles"), root));
		assertEquals(VARIABLE + "/ADWinIncludeFiles", PortablePaths.toPortable(inRoot("ADWinIncludeFiles") + File.separator, root));
		assertEquals(VARIABLE, PortablePaths.toPortable(root, root));
	}
	
	@Test
	void otherPathsAreStoredUnchanged() {
		assertEquals(root + "X" + File.separator + "ADWinIncludeFiles", PortablePaths.toPortable(root + "X" + File.separator + "ADWinIncludeFiles", root));
		assertEquals("/home/user/libraries", PortablePaths.toPortable("/home/user/libraries", root));
		assertEquals(VARIABLE + "/ADWinIncludeFiles", PortablePaths.toPortable(VARIABLE + "/ADWinIncludeFiles", root));
		assertNull(PortablePaths.toPortable(null, root));
	}
	
	@Test
	void variableIsResolvedAgainstRunningInstallation() {
		assertEquals(inRoot("ADWinIncludeFiles"), PortablePaths.resolve(VARIABLE + "/ADWinIncludeFiles", root));
		assertEquals(root, PortablePaths.resolve(VARIABLE, root));
		assertEquals(VARIABLE + "/ADWinIncludeFiles", PortablePaths.toPortable(PortablePaths.resolve(VARIABLE + "/ADWinIncludeFiles", root), root));
	}
	
	@Test
	void absolutePathOfAnotherInstallationIsMovedToRunningInstallation() {
		// Windows installation, other version
		assertEquals(inRoot("ADWinIncludeFiles"), PortablePaths.resolve("C:\\Users\\user\\DOCoMETRe\\plugins\\Libraries_1.0.0.202511131200\\includes\\ADWinIncludeFiles", root));
		// macOS installation
		assertEquals(inRoot("ArduinoUnoFunctions"), PortablePaths.resolve("/Applications/DOCoMETRe.app/Contents/Eclipse/plugins/Libraries_1.0.0.2025/includes/ArduinoUnoFunctions/", root));
		// Launched from Eclipse IDE
		assertEquals(inRoot("ADWinIncludeFiles"), PortablePaths.resolve("C:\\GIT\\DOCoMETRe\\Libraries\\includes\\ADWinIncludeFiles", root));
	}
	
	@Test
	void otherAbsolutePathsAreResolvedUnchanged() {
		// Folder unknown in running installation
		assertEquals("C:\\x\\Libraries_1\\includes\\Unknown", PortablePaths.resolve("C:\\x\\Libraries_1\\includes\\Unknown", root));
		// Not a Libraries plug-in folder
		assertEquals("/home/user/MyLibraries/includes/ADWinIncludeFiles", PortablePaths.resolve("/home/user/MyLibraries/includes/ADWinIncludeFiles", root));
		assertEquals("/home/user/libraries", PortablePaths.resolve("/home/user/libraries", root));
		// Libraries plug-in not found
		assertEquals(VARIABLE + "/ADWinIncludeFiles", PortablePaths.resolve(VARIABLE + "/ADWinIncludeFiles", null));
	}
	
}
