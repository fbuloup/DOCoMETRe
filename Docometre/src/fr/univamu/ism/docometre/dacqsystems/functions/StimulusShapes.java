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

import java.util.Arrays;

/**
 * Shapes applied to the samples of an analog stimulus in the stimulus editor (see StimulusModifyDialog).
 * 
 * A shape is applied between two times From and To (ms) : on the samples of indexes 
 * round(From * sampleFrequency / 1000) included to round(To * sampleFrequency / 1000) excluded.
 * The time t of a sample is measured from the first modified sample. If To is beyond the end of the 
 * signal, the signal is extended : the samples between its end and From are 0.
 * The value of the shape replaces the existing value of the sample or is combined with it : added for an
 * analog signal, logical OR for a digital signal (levels 0 and 1).
 */
public final class StimulusShapes {
	
	/**
	 * Maximum number of samples of a modified signal (200 MB of 32 bits floats)
	 */
	public static final int MAXIMUM_SAMPLES_NUMBER = 50_000_000;
	
	/**
	 * Value of a shape at time t (s) from its beginning, its duration (s) being known
	 */
	@FunctionalInterface
	public interface Shape {
		double getValue(double time, double duration);
	}
	
	/**
	 * How the value of the shape is combined with the existing value of a sample
	 */
	public enum Combination {
		REPLACE,
		// Analog signal
		ADD,
		// Digital signal : 1 if one of the two values is not 0, 0 otherwise
		OR;
		
		private double combine(double existingValue, double value) {
			switch (this) {
				case ADD: return existingValue + value;
				case OR: return existingValue != 0 || value != 0 ? 1 : 0;
				default: return value;
			}
		}
	}
	
	// Tolerance of the comparisons of times in periods (rounding errors)
	private static final double EPSILON = 1e-9;
	
	private StimulusShapes() {
	}
	
	/**
	 * v = amplitude
	 */
	public static Shape constant(double amplitude) {
		return (time, duration) -> amplitude;
	}
	
	/**
	 * Linear from firstAmplitude at From to secondAmplitude at To (To being excluded, the last modified 
	 * sample is just below secondAmplitude)
	 */
	public static Shape ramp(double firstAmplitude, double secondAmplitude) {
		return (time, duration) -> firstAmplitude + (secondAmplitude - firstAmplitude) * time / duration;
	}
	
	/**
	 * v = constant + amplitude * sin(2 * PI * frequency * t + phase), frequency in Hz, phase in degrees
	 */
	public static Shape sine(double amplitude, double frequency, double phase, double constant) {
		double phaseRadians = Math.toRadians(phase);
		return (time, duration) -> constant + amplitude * Math.sin(2 * Math.PI * frequency * time + phaseRadians);
	}
	
	/**
	 * Digital square signal : in each period (1 / frequency), initialState during initialStateTime (s), 
	 * then the opposite state until the end of the period. Frequency in Hz, states 0 or 1.
	 */
	public static Shape square(double frequency, int initialState, double initialStateTime) {
		double dutyCycle = initialStateTime * frequency;
		int oppositeState = initialState == 0 ? 1 : 0;
		return (time, duration) -> {
			double periods = time * frequency;
			double phase = periods - Math.floor(periods + EPSILON);
			return phase < dutyCycle - EPSILON ? initialState : oppositeState;
		};
	}
	
	/**
	 * Index of the sample at this time (ms)
	 */
	public static long getIndex(double time, double sampleFrequency) {
		return Math.round(time * sampleFrequency / 1000d);
	}
	
	/**
	 * @param values existing samples (null if none), not modified
	 * @param sampleFrequency sample frequency of the signal (Hz)
	 * @param from beginning (ms), included
	 * @param to end (ms), excluded
	 * @param combination combination of the values of the shape with the existing samples
	 * @return the modified samples, extended with zeros if To is beyond the end of the signal
	 * @throws IllegalArgumentException if no sample is between From and To or if the signal would have 
	 * more than MAXIMUM_SAMPLES_NUMBER samples
	 */
	public static float[] apply(float[] values, double sampleFrequency, double from, double to, Shape shape, Combination combination) {
		long fromIndex = getIndex(from, sampleFrequency);
		long toIndex = getIndex(to, sampleFrequency);
		if(!(sampleFrequency > 0) || fromIndex < 0 || toIndex <= fromIndex) throw new IllegalArgumentException("No sample between " + from + " ms and " + to + " ms");
		if(toIndex > MAXIMUM_SAMPLES_NUMBER) throw new IllegalArgumentException("More than " + MAXIMUM_SAMPLES_NUMBER + " samples");
		float[] newValues = values == null ? new float[0] : values;
		newValues = Arrays.copyOf(newValues, (int) Math.max(newValues.length, toIndex));
		double duration = (toIndex - fromIndex) / sampleFrequency;
		for (int i = (int) fromIndex; i < toIndex; i++) {
			double value = shape.getValue((i - fromIndex) / sampleFrequency, duration);
			newValues[i] = (float) combination.combine(newValues[i], value);
		}
		return newValues;
	}

}
