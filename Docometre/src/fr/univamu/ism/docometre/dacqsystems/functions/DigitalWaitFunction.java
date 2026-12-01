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
package fr.univamu.ism.docometre.dacqsystems.functions;

import java.util.ArrayList;

import org.eclipse.jface.viewers.ArrayContentProvider;
import org.eclipse.jface.viewers.ComboViewer;
import org.eclipse.jface.viewers.ISelectionChangedListener;
import org.eclipse.jface.viewers.LabelProvider;
import org.eclipse.jface.viewers.SelectionChangedEvent;
import org.eclipse.jface.viewers.ViewerComparator;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.ModifyEvent;
import org.eclipse.swt.events.ModifyListener;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Text;

import fr.univamu.ism.docometre.DocometreMessages;
import fr.univamu.ism.docometre.dacqsystems.Channel;
import fr.univamu.ism.docometre.dacqsystems.ChannelProperties;
import fr.univamu.ism.docometre.dacqsystems.DACQConfiguration;
import fr.univamu.ism.docometre.dacqsystems.Module;
import fr.univamu.ism.docometre.dacqsystems.Process;
import fr.univamu.ism.docometre.dacqsystems.adwin.ADWinDACQConfigurationProperties;
import fr.univamu.ism.docometre.dacqsystems.adwin.ADWinDigInOutChannelProperties;
import fr.univamu.ism.docometre.dacqsystems.adwin.ADWinDigInOutModule;
import fr.univamu.ism.docometre.dacqsystems.adwin.ADWinModuleProperties;
import fr.univamu.ism.docometre.dacqsystems.adwin.ADWinProcess;
import fr.univamu.ism.docometre.dacqsystems.arduinouno.ArduinoUnoBoardChannels;
import fr.univamu.ism.docometre.dacqsystems.arduinouno.ArduinoUnoCodeSegmentProperties;
import fr.univamu.ism.docometre.dacqsystems.arduinouno.ArduinoUnoDigInOutChannelProperties;
import fr.univamu.ism.docometre.dacqsystems.arduinouno.ArduinoUnoDigInOutModule;
import fr.univamu.ism.docometre.dacqsystems.arduinouno.ArduinoUnoProcess;
import fr.univamu.ism.docometre.scripteditor.actions.FunctionFactory;
import fr.univamu.ism.process.Block;
import fr.univamu.ism.process.ScriptSegmentType;

public final class DigitalWaitFunction extends GenericFunction {
	
	public static final String functionFileName = "DIGITAL_WAIT.FUN";
	
	private static final long serialVersionUID = 1L;
	
	private static final String channelNameKey = "channelName";
	private static final String channelValueKey = "channelValue";
	private static final String moduleNumberKey = "moduleNumber";
	private static final String channelNumberKey = "channelNumber";
	
	private String channelName;
	private String channelValue;
	
	@Override
	public String getFunctionFileName() {
		return functionFileName;
	}
	
	@Override
	public Object getGUI(Object titleAreaDialog, Object parent, Object context) {
		if(!(context instanceof Process)) return null;
		Composite container  = (Composite) parent;
		Composite paramContainer = new Composite(container, SWT.NORMAL);
		paramContainer.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		paramContainer.setLayout(new GridLayout(2, false));
		
		Label inputLabel = new Label(paramContainer, SWT.NORMAL);
		inputLabel.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));
		inputLabel.setText(DocometreMessages.SelectedDigitalInputLabel);
		
		ComboViewer channelComboViewer = new ComboViewer(paramContainer);
		channelComboViewer.getCombo().setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		channelComboViewer.setContentProvider(new ArrayContentProvider());
		channelComboViewer.setLabelProvider(new LabelProvider());
		channelComboViewer.setComparator(new ViewerComparator());
		
		ArrayList<Channel> channels = new ArrayList<>();
		Process adwinProcess = (Process) context;
		DACQConfiguration adwinDacqConfiguration = adwinProcess.getDACQConfiguration();
		Module[] modules = adwinDacqConfiguration.getModules();
		for (Module module : modules) {
			if(module instanceof ADWinDigInOutModule || module instanceof ArduinoUnoDigInOutModule) {
				Channel[] allChannels = module.getChannels();
				for (Channel channel : allChannels) {
					boolean addChannel = false;
					if(module instanceof ADWinDigInOutModule) addChannel = channel.getProperty(ADWinDigInOutChannelProperties.IN_OUT).equals(ADWinDigInOutChannelProperties.INPUT);
					if(module instanceof ArduinoUnoDigInOutModule) {
						addChannel = channel.getProperty(ArduinoUnoDigInOutChannelProperties.IN_OUT).equals(ArduinoUnoDigInOutChannelProperties.INPUT);
						addChannel = addChannel || channel.getProperty(ArduinoUnoDigInOutChannelProperties.IN_OUT).equals(ArduinoUnoDigInOutChannelProperties.INPUT_PULLUP);
						// Used and existing on the board (pins of the Uno, digital inputs DI0 to DI7 of the Portenta Machine Control)
						addChannel = addChannel && ArduinoUnoBoardChannels.isUsed(channel);
					}
					if(addChannel) channels.add(channel);
				}
			}
		}
		
		channelComboViewer.setInput(channels);
		channelComboViewer.addSelectionChangedListener(new ISelectionChangedListener() {
			@Override
			public void selectionChanged(SelectionChangedEvent event) {
				if(channelComboViewer.getCombo().getSelectionIndex() > -1) 
					getTransientProperties().put(channelNameKey, channelComboViewer.getCombo().getText());
			}
		});
		
		channelName  = getProperty(channelNameKey, "");
		channelComboViewer.getCombo().select(channelComboViewer.getCombo().indexOf(channelName));
		
		Label channelValueLabel = new Label(paramContainer, SWT.NORMAL);
		channelValueLabel.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));
		channelValueLabel.setText(DocometreMessages.ValueLabel);
		
		Text channelValueText = new Text(paramContainer, SWT.BORDER);
		channelValueText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		channelValueText.addModifyListener(new ModifyListener() {
			@Override
			public void modifyText(ModifyEvent e) {
				getTransientProperties().put(channelValueKey, channelValueText.getText());
			}
		});
		channelValue  = getProperty(channelValueKey, "");
		channelValueText.setText(channelValue);
		
		addCommentField(paramContainer, 1, context);
		
		return paramContainer;
	}
	
	
	
	@Override
	public String getCode(Object context, Object step, Object...objects) {
		if(!isActivated()) return GenericFunction.getCommentedCode(this, context);
		String code = "";
		Process process = (Process) context;
		DACQConfiguration dacqConfiguration = process.getDACQConfiguration();
		if(process instanceof ADWinProcess) {
			if(step == ScriptSegmentType.INITIALIZE || step == ScriptSegmentType.LOOP || step == ScriptSegmentType.FINALIZE) {
				// Récupérer la bonne propriété dans le fichier functionFileName en fonction du bon device : Gold ou Pro ET du bon CPU : I ou II
				// FUNCTION_CODE_GOLD_I ou FUNCTION_CODE_GOLD_II ou FUNCTION_CODE_PRO_I ou FUNCTION_CODE_PRO_II
				code = code + "\nREM Digital Wait Function\n\n";
				String systemType = dacqConfiguration.getProperty(ADWinDACQConfigurationProperties.SYSTEM_TYPE);
				String cpuType = dacqConfiguration.getProperty(ADWinDACQConfigurationProperties.CPU_TYPE);
				String key = FUNCTION_CODE + "_" + systemType + "_" + cpuType;
				String temporaryCode = FunctionFactory.getProperty(process, functionFileName, key.toUpperCase());

				channelName  = getProperty(channelNameKey, "");
				channelValue  = getProperty(channelValueKey, "");
				
				Module[] modules = dacqConfiguration.getModules();
				ADWinDigInOutModule foundModule = null;
				Channel foundChannel = null;
				for (Module module : modules) {
					if(module instanceof ADWinDigInOutModule) {
						ADWinDigInOutModule adwinDigInOutModule = (ADWinDigInOutModule) module;
						Channel[] channels = adwinDigInOutModule.getChannels();
						for (Channel channel : channels) {
							 String localChannelName = channel.getProperty(ChannelProperties.NAME);
							 if(channelName.equals(localChannelName)) {
								 foundModule = adwinDigInOutModule;
								 foundChannel = channel;
								 break;
							 }
						}
					}
				}
				if(foundModule != null && foundChannel != null) {
					String channelNumber = foundChannel.getProperty(ChannelProperties.CHANNEL_NUMBER);
					String moduleNumber = foundModule.getProperty(ADWinModuleProperties.MODULE_NUMBER);
					temporaryCode = temporaryCode.replaceAll(channelNameKey, channelName);
					temporaryCode = temporaryCode.replaceAll(channelNumberKey, channelNumber).replaceAll(moduleNumberKey, moduleNumber);
					temporaryCode = temporaryCode.replaceAll(channelValueKey, channelValue);
					code = code + temporaryCode + "\n\n";
				}
			}
		}
		if(process instanceof ArduinoUnoProcess) {
			String hashCode = String.valueOf(hashCode());
			if(step == ArduinoUnoCodeSegmentProperties.DECLARATION) {
				code = code + "// Digital Wait Function declaration\n";
				String key = ArduinoUnoCodeSegmentProperties.DECLARATION.toString();
				String temporaryCode = FunctionFactory.getProperty(process, functionFileName, key.toUpperCase());
				code = code + temporaryCode.replaceAll("HashCode", hashCode);
			}
			if(step == ScriptSegmentType.INITIALIZE || step == ScriptSegmentType.LOOP || step == ScriptSegmentType.FINALIZE) {
				// Récupérer la bonne propriété dans le fichier functionFileName en fonction du bon device 
				String indent = (step == ScriptSegmentType.FINALIZE) ? UNO_FINALIZE_INDENT : UNO_DEFAULT_INDENT;
				code = code + "\n" +  indent + "// Digital Wait Function\n";
				String key = FUNCTION_CODE;
				// Code of the board (FUNCTION_CODE_R3 for the Uno R3, FUNCTION_CODE_PMC for the Portenta Machine Control, see getArduinoProperty())
				String temporaryCode = getArduinoProperty(process, functionFileName, key.toUpperCase(), dacqConfiguration);

				channelName  = getProperty(channelNameKey, "");
				channelValue  = getProperty(channelValueKey, "");
				
				Module[] modules = dacqConfiguration.getModules();
				ArduinoUnoDigInOutModule foundModule = null;
				Channel foundChannel = null;
				for (Module module : modules) {
					if(module instanceof ArduinoUnoDigInOutModule) {
						ArduinoUnoDigInOutModule arduinoUnoDigInOutModule = (ArduinoUnoDigInOutModule) module;
						Channel[] channels = arduinoUnoDigInOutModule.getChannels();
						for (Channel channel : channels) {
							 String localChannelName = channel.getProperty(ChannelProperties.NAME);
							 if(channelName.equals(localChannelName)) {
								 foundModule = arduinoUnoDigInOutModule;
								 foundChannel = channel;
								 break;
							 }
						}
					}
				}
				if(foundModule != null && foundChannel != null) {
					String channelNumber = foundChannel.getProperty(ChannelProperties.CHANNEL_NUMBER);
					temporaryCode = UNO_DEFAULT_INDENT + temporaryCode.replaceAll(channelNameKey, channelName).replaceAll(channelNumberKey, channelNumber);
					temporaryCode = temporaryCode.replaceAll(channelValueKey, channelValue);
					temporaryCode = temporaryCode.replaceAll("HashCode", hashCode);
					code = code + temporaryCode + "\n";
				}
			}
		}
		return code;
	}
	
	@Override
	public Block clone() {
		DigitalWaitFunction function = new DigitalWaitFunction();
		super.clone(function);
		return function;
	}

}
