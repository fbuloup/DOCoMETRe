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

import java.util.Comparator;

/**
 * Comparison of resources names (subjects, sessions, trials...), without Eclipse dependencies, as in the
 * Experiments view : two names ending with a number and having the same prefix are compared by these
 * numbers (e.g. Session2 before Session10), other names are compared alphabetically.
 * <p>
 * Numbers are compared whatever their number of digits (no overflow, e.g. names holding dates), and
 * prefixes are compared as plain text (no regular expression).
 */
public final class ResourceNamesComparator implements Comparator<String> {
	
	/**
	 * Shared instance
	 */
	public static final ResourceNamesComparator INSTANCE = new ResourceNamesComparator();
	
	private ResourceNamesComparator() {
	}
	
	/**
	 * @param name a resource name
	 * @return the index of the first digit of the number ending this name, name length if name does not
	 * end with a digit
	 */
	private static int getNumberStartIndex(String name) {
		int index = name.length();
		while(index > 0 && isDigit(name.charAt(index - 1))) index--;
		return index;
	}
	
	private static boolean isDigit(char c) {
		return c >= '0' && c <= '9';
	}
	
	/**
	 * @param number1 a number made of digits only
	 * @param number2 a number made of digits only
	 * @return the comparison of the values of these numbers, whatever their number of digits
	 */
	private static int compareNumbers(String number1, String number2) {
		// Leading zeros are ignored
		int start1 = 0;
		while(start1 < number1.length() - 1 && number1.charAt(start1) == '0') start1++;
		int start2 = 0;
		while(start2 < number2.length() - 1 && number2.charAt(start2) == '0') start2++;
		number1 = number1.substring(start1);
		number2 = number2.substring(start2);
		// Greater number of digits means greater value, otherwise digits are compared one by one
		if(number1.length() != number2.length()) return Integer.compare(number1.length(), number2.length());
		return number1.compareTo(number2);
	}
	
	/**
	 * @param name1 a resource name
	 * @param name2 a resource name
	 * @return null if these names don't both end with a number, or if their prefixes (part before the number)
	 * are different. Otherwise the comparison of their numbers (or of the names if numbers are equal, e.g. 
	 * Session01 and Session1).
	 */
	public static Integer compareNumericalSuffixes(String name1, String name2) {
		if(name1 == null || name2 == null) return null;
		int index1 = getNumberStartIndex(name1);
		int index2 = getNumberStartIndex(name2);
		if(index1 == name1.length() || index2 == name2.length()) return null;
		String prefix1 = name1.substring(0, index1);
		String prefix2 = name2.substring(0, index2);
		if(!prefix1.equals(prefix2)) return null;
		int result = compareNumbers(name1.substring(index1), name2.substring(index2));
		if(result == 0) result = name1.compareTo(name2);
		return result;
	}
	
	/**
	 * Names with the same prefix ending with a number are compared by these numbers, other names
	 * are compared alphabetically.
	 */
	@Override
	public int compare(String name1, String name2) {
		Integer result = compareNumericalSuffixes(name1, name2);
		if(result != null) return result;
		return name1.compareTo(name2);
	}

}
