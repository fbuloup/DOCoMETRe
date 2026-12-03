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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.File;

import org.junit.jupiter.api.Test;

public class StimulusPathsTest {
	
	private static final String EXPERIMENT = StimulusPaths.EXPERIMENT_VARIABLE;
	private static final String WORKSPACE = StimulusPaths.WORKSPACE_VARIABLE;
	
	private static String workspace() {
		return new File("workspace").getAbsolutePath();
	}
	
	private static String experiment() {
		return new File(workspace(), "MyExperiment").getPath();
	}
	
	private static String file(String root, String... segments) {
		File file = new File(root);
		for (String segment : segments) file = new File(file, segment);
		return file.getPath();
	}
	
	@Test
	public void fileOfExperimentIsRelativeToExperiment() {
		String path = file(experiment(), "Stimuli", "ramp.samples");
		assertEquals(EXPERIMENT + "/Stimuli/ramp.samples", StimulusPaths.toPortable(path, experiment(), workspace()));
		assertEquals(EXPERIMENT + "/ramp.samples", StimulusPaths.toPortable(file(experiment(), "ramp.samples"), experiment(), workspace()));
	}
	
	@Test
	public void fileOfAnotherExperimentIsRelativeToWorkspace() {
		String path = file(workspace(), "OtherExperiment", "ramp.samples");
		assertEquals(WORKSPACE + "/OtherExperiment/ramp.samples", StimulusPaths.toPortable(path, experiment(), workspace()));
		// Experiment whose name begins with the name of the experiment of the process
		path = file(workspace(), "MyExperiment2", "ramp.samples");
		assertEquals(WORKSPACE + "/MyExperiment2/ramp.samples", StimulusPaths.toPortable(path, experiment(), workspace()));
	}
	
	@Test
	public void fileOutOfWorkspaceIsKeptAsIs() {
		String path = new File(new File("elsewhere"), "ramp.samples").getAbsolutePath();
		assertEquals(path, StimulusPaths.toPortable(path, experiment(), workspace()));
		// Unknown experiment and workspace
		path = file(experiment(), "ramp.samples");
		assertEquals(path, StimulusPaths.toPortable(path, null, null));
		// The workspace folder itself is not a file of the workspace
		assertEquals(workspace(), StimulusPaths.toPortable(workspace(), experiment(), workspace()));
	}
	
	@Test
	public void unknownExperimentFallsBackToWorkspace() {
		String path = file(experiment(), "ramp.samples");
		assertEquals(WORKSPACE + "/MyExperiment/ramp.samples", StimulusPaths.toPortable(path, null, workspace()));
	}
	
	@Test
	public void portablePathsAreKept() {
		assertEquals(EXPERIMENT + "/Stimuli/ramp.samples", StimulusPaths.toPortable(EXPERIMENT + "\\Stimuli\\ramp.samples", experiment(), workspace()));
		assertEquals(WORKSPACE + "/Other/ramp.samples", StimulusPaths.toPortable(WORKSPACE + "/Other/ramp.samples", experiment(), workspace()));
	}
	
	@Test
	public void portablePathsAreResolved() {
		assertEquals(file(experiment(), "Stimuli", "ramp.samples"), StimulusPaths.resolve(EXPERIMENT + "/Stimuli/ramp.samples", experiment(), workspace()));
		assertEquals(file(workspace(), "Other", "ramp.samples"), StimulusPaths.resolve(WORKSPACE + "/Other/ramp.samples", experiment(), workspace()));
		// Experiment imported with another name, in another workspace
		String importedExperiment = file(new File("otherWorkspace").getAbsolutePath(), "Imported");
		assertEquals(file(importedExperiment, "Stimuli", "ramp.samples"), StimulusPaths.resolve(EXPERIMENT + "/Stimuli/ramp.samples", importedExperiment, workspace()));
	}
	
	@Test
	public void roundTrip() {
		String path = file(experiment(), "Stimuli", "ramp.samples");
		assertEquals(path, StimulusPaths.resolve(StimulusPaths.toPortable(path, experiment(), workspace()), experiment(), workspace()));
		path = file(workspace(), "Other", "ramp.samples");
		assertEquals(path, StimulusPaths.resolve(StimulusPaths.toPortable(path, experiment(), workspace()), experiment(), workspace()));
	}
	
	@Test
	public void otherPathsAreNotModified() {
		String path = new File("elsewhere", "ramp.samples").getAbsolutePath();
		assertEquals(path, StimulusPaths.resolve(path, experiment(), workspace()));
		// Variable which can't be resolved
		assertEquals(EXPERIMENT + "/ramp.samples", StimulusPaths.resolve(EXPERIMENT + "/ramp.samples", null, workspace()));
		assertNull(StimulusPaths.resolve(null, experiment(), workspace()));
		assertEquals("", StimulusPaths.resolve("", experiment(), workspace()));
		assertEquals("", StimulusPaths.toPortable("", experiment(), workspace()));
	}
	
}
