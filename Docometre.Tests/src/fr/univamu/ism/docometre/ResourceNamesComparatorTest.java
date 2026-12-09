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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

public class ResourceNamesComparatorTest {
	
	private static List<String> sort(String... names) {
		List<String> list = new ArrayList<>(Arrays.asList(names));
		Collections.sort(list, ResourceNamesComparator.INSTANCE);
		return list;
	}
	
	@Test
	public void samePrefixNamesAreSortedByNumbers() {
		assertEquals(Arrays.asList("Session1", "Session2", "Session10"), sort("Session10", "Session2", "Session1"));
		assertEquals(Arrays.asList("Trial_1", "Trial_9", "Trial_10", "Trial_100"), sort("Trial_100", "Trial_10", "Trial_9", "Trial_1"));
	}
	
	@Test
	public void differentPrefixesAreSortedAlphabeticallyAsInExperimentsView() {
		// Numbers are not compared when prefixes are different
		assertEquals(Arrays.asList("Apprentissage2", "Familiarisation1"), sort("Familiarisation1", "Apprentissage2"));
		assertNull(ResourceNamesComparator.compareNumericalSuffixes("Apprentissage2", "Familiarisation1"));
		assertNull(ResourceNamesComparator.compareNumericalSuffixes("Session", "Session1"));
		assertEquals(Arrays.asList("PostTest", "PreTest"), sort("PreTest", "PostTest"));
	}
	
	@Test
	public void longNumbersDoNotOverflow() {
		assertEquals(Arrays.asList("S20240312", "S20240312153000", "S99999999999999999999"), sort("S99999999999999999999", "S20240312153000", "S20240312"));
	}
	
	@Test
	public void leadingZerosAreIgnoredAndOrderIsTotal() {
		assertTrue(ResourceNamesComparator.compareNumericalSuffixes("Session02", "Session10") < 0);
		assertTrue(ResourceNamesComparator.compareNumericalSuffixes("Session01", "Session1") != 0);
		assertTrue(ResourceNamesComparator.compareNumericalSuffixes("Session0", "Session00") != 0);
	}
	
	@Test
	public void prefixesWithRegularExpressionCharactersAreAccepted() {
		assertEquals(Arrays.asList("S.(a+)2", "S.(a+)10"), sort("S.(a+)10", "S.(a+)2"));
		assertEquals(Arrays.asList("1", "2", "10"), sort("10", "2", "1"));
	}

}
