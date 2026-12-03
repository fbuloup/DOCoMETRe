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
package fr.univamu.ism.docometre.dacqsystems.functions;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

public class StimulusShapesTest {
	
	private static final float DELTA = 1e-5f;
	
	@Test
	public void constantReplacesFromIncludedToExcluded() {
		float[] values = {1, 1, 1, 1, 1};
		// 1000 Hz : From 1 ms = index 1, To 3 ms = index 3 (excluded)
		float[] newValues = StimulusShapes.apply(values, 1000, 1, 3, StimulusShapes.constant(5), false);
		assertArrayEquals(new float[] {1, 5, 5, 1, 1}, newValues, DELTA);
		assertArrayEquals(new float[] {1, 1, 1, 1, 1}, values, DELTA);
		assertNotSame(values, newValues);
	}
	
	@Test
	public void constantIsAddedToExistingValues() {
		float[] newValues = StimulusShapes.apply(new float[] {1, 2, 3, 4}, 1000, 1, 3, StimulusShapes.constant(10), true);
		assertArrayEquals(new float[] {1, 12, 13, 4}, newValues, DELTA);
	}
	
	@Test
	public void signalIsExtendedWithZeros() {
		float[] newValues = StimulusShapes.apply(new float[] {1, 2}, 1000, 4, 6, StimulusShapes.constant(3), false);
		assertArrayEquals(new float[] {1, 2, 0, 0, 3, 3}, newValues, DELTA);
	}
	
	@Test
	public void emptySignalIsCreated() {
		assertArrayEquals(new float[] {7, 7, 7}, StimulusShapes.apply(new float[0], 1000, 0, 3, StimulusShapes.constant(7), true), DELTA);
		assertArrayEquals(new float[] {0, 7}, StimulusShapes.apply(null, 1000, 1, 2, StimulusShapes.constant(7), false), DELTA);
	}
	
	@Test
	public void rampGoesFromFirstToSecondAmplitude() {
		// 4 samples from index 0 : 0, 0.25, 0.5 and 0.75 of the way, To being excluded
		float[] newValues = StimulusShapes.apply(new float[0], 1000, 0, 4, StimulusShapes.ramp(2, 6), false);
		assertArrayEquals(new float[] {2, 3, 4, 5}, newValues, DELTA);
	}
	
	@Test
	public void sineTimeIsMeasuredFromFromAndPhaseInDegrees() {
		// 4 Hz sampled at 16 Hz : a quarter of period per sample. From = 250 ms = index 4
		float[] newValues = StimulusShapes.apply(new float[0], 16, 250, 500, StimulusShapes.sine(2, 4, 0, 1), false);
		assertEquals(8, newValues.length);
		assertArrayEquals(new float[] {0, 0, 0, 0, 1, 3, 1, -1}, newValues, DELTA);
		newValues = StimulusShapes.apply(new float[0], 16, 0, 250, StimulusShapes.sine(1, 4, 90, 0), false);
		assertArrayEquals(new float[] {1, 0, -1, 0}, newValues, DELTA);
	}
	
	@Test
	public void indexesAreRounded() {
		assertEquals(3, StimulusShapes.getIndex(2.6, 1000));
		assertEquals(2, StimulusShapes.getIndex(2.4, 1000));
		assertEquals(25, StimulusShapes.getIndex(2.5, 10000));
	}
	
	@Test
	public void invalidIntervalsAreRefused() {
		assertThrows(IllegalArgumentException.class, () -> StimulusShapes.apply(new float[0], 1000, 3, 3, StimulusShapes.constant(1), false));
		assertThrows(IllegalArgumentException.class, () -> StimulusShapes.apply(new float[0], 1000, 3, 1, StimulusShapes.constant(1), false));
		assertThrows(IllegalArgumentException.class, () -> StimulusShapes.apply(new float[0], 1000, 1.1, 1.2, StimulusShapes.constant(1), false));
		assertThrows(IllegalArgumentException.class, () -> StimulusShapes.apply(new float[0], 1000, -1, 1, StimulusShapes.constant(1), false));
		assertThrows(IllegalArgumentException.class, () -> StimulusShapes.apply(new float[0], 1000, 0, 1e9, StimulusShapes.constant(1), false));
	}

}
