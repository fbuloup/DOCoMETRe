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
 *  - Frank Buloup - frank.buloup@univ-amu.fr - initial API and implementation [25/03/2020]
 ******************************************************************************/
package fr.univamu.ism.docometre.dacqsystems.charts;

import java.io.IOException;
import java.nio.FloatBuffer;

import fr.univamu.ism.docometre.chartxyz.CurveData;
import fr.univamu.ism.docometre.chartxyz.IRTSWTXYZSerie;
import fr.univamu.ism.docometre.dacqsystems.AbstractElement;
import fr.univamu.ism.docometre.dacqsystems.Channel;
import fr.univamu.ism.docometre.dacqsystems.ChannelObserver;
import fr.univamu.ism.docometre.dacqsystems.ChannelProperties;
import fr.univamu.ism.docometre.dacqsystems.Property;
import fr.univamu.ism.docometre.dacqsystems.PropertyObserver;

public class XYZCurveConfiguration extends CurveConfiguration implements PropertyObserver, ChannelObserver  {

	private static final long serialVersionUID = 1L;
	
	private Channel xChannel;
	private Channel yChannel;
	private Channel zChannel;
	
	transient private Double[] xValues;
	transient private Double[] yValues;
	transient private Double[] zValues;
	
	transient private Double[] xValuesToSerie;
	transient private Double[] yValuesToSerie;
	transient private Double[] zValuesToSerie;
	
	transient private Double[] tempValues = new Double[0];
	
	transient private IRTSWTXYZSerie serie;
	
	public XYZCurveConfiguration(Channel xChannel, Channel yChannel, Channel zChannel) {
		XYZCurveConfigurationProperties.populateProperties(this);
		this.xChannel = xChannel;
		this.yChannel = yChannel;
		this.zChannel = zChannel;
		setProperty(XYZCurveConfigurationProperties.X_CHANNEL_NAME, xChannel.getID());
		setProperty(XYZCurveConfigurationProperties.Y_CHANNEL_NAME, yChannel.getID());
		setProperty(XYZCurveConfigurationProperties.Z_CHANNEL_NAME, zChannel.getID());
		initializeObservers();
	}
	
	@Override
	public void initializeObservers() {
		xChannel.addObserver((PropertyObserver)this);
		xChannel.addChannelObserver((ChannelObserver)this);
		yChannel.addObserver((PropertyObserver)this);
		yChannel.addChannelObserver((ChannelObserver)this);
		zChannel.addObserver((PropertyObserver)this);
		zChannel.addChannelObserver((ChannelObserver)this);
	}

	public Channel getXChannel() {
		return xChannel;
	}

	public Channel getYChannel() {
		return yChannel;
	}
	
	public Channel getZChannel() {
		return zChannel;
	}
	
	// Override in order to initialize observers 
	private void readObject(java.io.ObjectInputStream in) throws IOException, ClassNotFoundException {
		in.defaultReadObject();
		initializeObservers();
	}
	
	/**
	 * Clears the samples of the serie, which is kept, for a new execution
	 * (UI thread, while no execution is running). Nothing to do if there is no
	 * serie (curve not created because of different sample frequencies).
	 * 
	 * @return false if the serie can not be cleared (serie of another library
	 * than "SWT + OpenGL v2")
	 */
	public boolean clearSerie() {
		IRTSWTXYZSerie currentSerie = serie;
		if(currentSerie == null) return true;
		if(!(currentSerie instanceof CurveData)) return false;
		setSerie(currentSerie); // values in progress removed
		((CurveData<?>)currentSerie).clear();
		return true;
	}
	
	public void setSerie(IRTSWTXYZSerie serie) {
		this.serie = serie;
		xValues = new Double[0];
		yValues = new Double[0];
		zValues = new Double[0];
		xValuesToSerie = new Double[0];
		yValuesToSerie = new Double[0];
		zValuesToSerie = new Double[0];
		tempValues = new Double[0];
	}

	@Override
	public boolean mustBeRemoved(Object object) {
		return object == xChannel || object == yChannel || object == zChannel;
	}

	@Override
	public Object clone() throws CloneNotSupportedException {
		return XYZCurveConfigurationProperties.clone(this);
	}

	@Override
	public void update(FloatBuffer floatBuffer, String channelID) {
		if(serie != null) {
			floatBuffer.flip();
			float[] values = new float[floatBuffer.remaining()];
			if(values.length > 0) floatBuffer.get(values);
			Double[] newValues = new Double	[values.length];
			for (int i = 0; i < newValues.length; i++) newValues[i] = (double) values[i];
			
			if(xChannel.getID().equals(channelID)) {
				tempValues = new Double[xValues.length];
				System.arraycopy(xValues, 0, tempValues, 0, xValues.length);
				xValues = new Double[xValues.length + newValues.length];
				System.arraycopy(tempValues, 0, xValues, 0, tempValues.length);
				System.arraycopy(newValues, 0, xValues, tempValues.length, newValues.length);
			}
			if(yChannel.getID().equals(channelID)) {
				tempValues = new Double[yValues.length];
				System.arraycopy(yValues, 0, tempValues, 0, yValues.length);
				yValues = new Double[yValues.length + newValues.length];
				System.arraycopy(tempValues, 0, yValues, 0, tempValues.length);
				System.arraycopy(newValues, 0, yValues, tempValues.length, newValues.length);
			}
			if(zChannel.getID().equals(channelID)) {
				tempValues = new Double[zValues.length];
				System.arraycopy(zValues, 0, tempValues, 0, zValues.length);
				zValues = new Double[zValues.length + newValues.length];
				System.arraycopy(tempValues, 0, zValues, 0, tempValues.length);
				System.arraycopy(newValues, 0, zValues, tempValues.length, newValues.length);
			}

			int n = Math.min(xValues.length, Math.min(yValues.length, zValues.length));
			
			if(n > 0) {
				xValuesToSerie = new Double[n];
				yValuesToSerie = new Double[n];
				zValuesToSerie = new Double[n];
				System.arraycopy(xValues, 0, xValuesToSerie, 0, n);
				System.arraycopy(yValues, 0, yValuesToSerie, 0, n);
				System.arraycopy(zValues, 0, zValuesToSerie, 0, n);
				serie.addPoints(xValuesToSerie, yValuesToSerie, zValuesToSerie);
				tempValues = new Double[xValues.length - n];
				System.arraycopy(xValues, n, tempValues, 0, tempValues.length);
				xValues = tempValues;
				tempValues = new Double[yValues.length - n];
				System.arraycopy(yValues, n, tempValues, 0, tempValues.length);
				yValues = tempValues;
				tempValues = new Double[zValues.length - n];
				System.arraycopy(zValues, n, tempValues, 0, tempValues.length);
				zValues = tempValues;
			}
		}		
		
	}

	@Override
	public void update(Property property, Object newValue, Object oldValue, AbstractElement element) {
		// Parentheses : without them, any property of yChannel or zChannel was handled (e.g. a calibration property, oldValue null)
		if(property == ChannelProperties.NAME && (element == xChannel || element == yChannel || element == zChannel)) {
			if(element == xChannel) setProperty(OscilloCurveConfigurationProperties.CHANNEL_NAME, xChannel.getProperty(ChannelProperties.NAME));
			if(element == yChannel) setProperty(OscilloCurveConfigurationProperties.CHANNEL_NAME, yChannel.getProperty(ChannelProperties.NAME));
			if(element == zChannel) setProperty(OscilloCurveConfigurationProperties.CHANNEL_NAME, zChannel.getProperty(ChannelProperties.NAME));
			notifyObservers(property, newValue, oldValue);
		}
		if(property == ChannelProperties.TRANSFER && (element == xChannel || element == yChannel || element == zChannel)) {
			if("false".equals(newValue) && "true".equals(oldValue)) {
				if(element == xChannel) notifyObservers(ChartConfigurationProperties.UNTRANSFERED_CHANNEL, null, xChannel);
				if(element == yChannel) notifyObservers(ChartConfigurationProperties.UNTRANSFERED_CHANNEL, null, yChannel);
				if(element == zChannel) notifyObservers(ChartConfigurationProperties.UNTRANSFERED_CHANNEL, null, zChannel);
			}
		}
		
//		if(property == ChannelProperties.SAMPLE_FREQUENCY && element == xChannel || element == yChannel) {
//			sampleFrequency = Double.parseDouble(channel.getProperty(ChannelProperties.SAMPLE_FREQUENCY));
//		}
//		if(property == ChannelProperties.REMOVE && element == oldValue) {
//			chartConfiguration.removeCurveConfiguration(this);
////			setProperty(OscilloCurveConfigurationProperties.CHANNEL_NAME, "");
//			notifyObservers(property, newValue, oldValue);
//		}
		
	}
	
}
