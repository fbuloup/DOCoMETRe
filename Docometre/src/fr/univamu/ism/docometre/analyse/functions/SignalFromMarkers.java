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
 *  - Frank Buloup - frank.buloup@univ-amu.fr - initial API and implementation [15/12/2026]
 ******************************************************************************/
package fr.univamu.ism.docometre.analyse.functions;

import java.util.Arrays;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.jface.viewers.ComboViewer;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.viewers.LabelProvider;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.ModifyEvent;
import org.eclipse.swt.events.ModifyListener;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Text;

import fr.univamu.ism.docometre.Activator;
import fr.univamu.ism.docometre.DocometreMessages;
import fr.univamu.ism.docometre.analyse.MathEngineFactory;
import fr.univamu.ism.docometre.analyse.SelectedExprimentContributionItem;
import fr.univamu.ism.docometre.analyse.datamodel.Channel;
import fr.univamu.ism.docometre.analyse.editors.ChannelsContentProvider;
import fr.univamu.ism.docometre.dacqsystems.functions.GenericFunction;
import fr.univamu.ism.docometre.dialogs.FunctionalBlockConfigurationDialog;
import fr.univamu.ism.docometre.scripteditor.actions.FunctionFactory;
import fr.univamu.ism.process.Block;
import fr.univamu.ism.process.Script;

/**
 * Signal from markers function : creates a signal whose samples are the values of a markers group interpolated 
 * at the sample times of a reference signal (sample frequency, samples numbers, front and end cuts).
 * Interpolation is constant (value held until the next marker), linear or quadratic (PCHIP, no overshoot).
 * First and last values are extended to the trial bounds. Markers at the same time are replaced by their mean, 
 * the first or the last one. With angular values, values are unwrapped (period), interpolated, then wrapped into 
 * [0, period[ (or [-period/2, period/2[ when a marker value is negative), and the mean of duplicates is circular.
 * Trials that are not selected, or without marker, are NaN.
 * The output signal name is the reference signal name followed by a suffix (the markers group label by default).
 */
public class SignalFromMarkers extends GenericFunction {
	
	private static final long serialVersionUID = 1L;
	
	public static final String functionFileName = "SIGNAL_FROM_MARKERS.FUN";
	
	// Keys are also the placeholders replaced in the function code : 
	// none of them must be a substring of another one or of the code itself
	private static final String trialsListKey = "trialsList";
	private static final String sourceMarkersKey = "sourceMarkers";
	private static final String referenceSignalKey = "referenceSignal";
	private static final String outputSignalSuffixKey = "outputSignal";
	private static final String interpolationKey = "interpolationMode";
	private static final String duplicatesKey = "duplicatesMode";
	private static final String angularKey = "angularOption";
	private static final String periodKey = "angularPeriod";
	
	// Values replaced in the function code, in the order of the combo items
	private static final String[] interpolationModes = new String[] {"Constant", "Linear", "Quadratic"};
	private static final String[] duplicatesModes = new String[] {"Mean", "First", "Last"};
	
	private static final String defaultPeriod = "360";
	
	transient private FunctionalBlockConfigurationDialog functionalBlockConfigurationDialog;
	
	@Override
	public String getFunctionFileName() {
		return functionFileName;
	}
	
	@Override
	public Object getGUI(Object functionalBlockConfigurationDialog, Object parent, Object context) {
		if(!(context instanceof Script)) return null;
		
		Composite container  = (Composite) parent;
		Composite paramContainer = new Composite(container, SWT.NORMAL);
		paramContainer.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		paramContainer.setLayout(new GridLayout(3, false));
		
		this.functionalBlockConfigurationDialog = (FunctionalBlockConfigurationDialog) functionalBlockConfigurationDialog;
		
		if(!checkPreBuildGUI(this.functionalBlockConfigurationDialog, paramContainer, 3, context)) {
			return paramContainer;
		}
		
		// Trials list
		Label trialsListLabel = new Label(paramContainer, SWT.NONE);
		trialsListLabel.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));
		trialsListLabel.setText(FunctionsMessages.TrialsList);
		Text trialsListText = new Text(paramContainer, SWT.BORDER);
		trialsListText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		String value  = getProperty(trialsListKey, GenericFunction.lastTrialsList);
		trialsListText.setText(value);
		trialsListText.addModifyListener(new ModifyListener() {
			@Override
			public void modifyText(ModifyEvent e) {
				SignalFromMarkers.this.functionalBlockConfigurationDialog.setErrorMessage(null);
				String regExp = "^(?!([ \\d]*-){2})\\d+(?: *[-,:;] *\\d+)*$";
				Matcher matcher = Pattern.compile(regExp).matcher(trialsListText.getText());
				if(matcher.matches()) {
					getTransientProperties().put(trialsListKey, trialsListText.getText());
					GenericFunction.lastTrialsList = trialsListText.getText();
				} else {
					String message = NLS.bind(FunctionsMessages.TrialsListNotValidLabel, trialsListText.getText());
					SignalFromMarkers.this.functionalBlockConfigurationDialog.setErrorMessage(message);
				}
			}
		});
		
		// Markers group
		Label markersLabel = new Label(paramContainer, SWT.NONE);
		markersLabel.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));
		markersLabel.setText(FunctionsMessages.SFMMarkersLabel);
		ComboViewer markersComboViewer = new ComboViewer(paramContainer, SWT.BORDER);
		markersComboViewer.getCombo().setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		value = getProperty(sourceMarkersKey, "");
		markersComboViewer.getCombo().setText(value);
		ChannelsContentProvider markersContentProvider = new ChannelsContentProvider(false, false, false, true, false, false, false);
		markersComboViewer.setContentProvider(markersContentProvider);
		markersComboViewer.setLabelProvider(FunctionsHelper.createTextProvider());
		markersComboViewer.setInput(SelectedExprimentContributionItem.selectedExperiment);
		selectChannel(markersComboViewer, value);
		markersComboViewer.getCombo().addModifyListener(new ModifyListener() {
			@Override
			public void modifyText(ModifyEvent e) {
				SignalFromMarkers.this.functionalBlockConfigurationDialog.setErrorMessage(null);
				getTransientProperties().put(sourceMarkersKey, markersComboViewer.getCombo().getText());
			}
		});
		FunctionsHelper.addChannelsSelectionButton(paramContainer, "...", markersComboViewer, markersContentProvider);
		
		// Reference signal : sample frequency, samples numbers, front and end cuts
		Label referenceSignalLabel = new Label(paramContainer, SWT.NONE);
		referenceSignalLabel.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));
		referenceSignalLabel.setText(FunctionsMessages.SFMReferenceSignalLabel);
		ComboViewer referenceSignalComboViewer = new ComboViewer(paramContainer, SWT.BORDER);
		referenceSignalComboViewer.getCombo().setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		value  = getProperty(referenceSignalKey, "");
		referenceSignalComboViewer.getCombo().setText(value);
		ChannelsContentProvider signalsContentProvider = new ChannelsContentProvider(true, false, false, false, false, false, false);
		referenceSignalComboViewer.setContentProvider(signalsContentProvider);
		referenceSignalComboViewer.setLabelProvider(LabelProvider.createTextProvider(new Function<Object, String>() {
			@Override
			public String apply(Object t) {
				if(!(t instanceof Channel)) return null;
				Channel channel = (Channel)t;
				if(channel.isSignal()) return channel.getFullName();
				return null;
			}
		}));
		referenceSignalComboViewer.setInput(SelectedExprimentContributionItem.selectedExperiment);
		selectChannel(referenceSignalComboViewer, value);
		referenceSignalComboViewer.getCombo().addModifyListener(new ModifyListener() {
			@Override
			public void modifyText(ModifyEvent e) {
				SignalFromMarkers.this.functionalBlockConfigurationDialog.setErrorMessage(null);
				getTransientProperties().put(referenceSignalKey, referenceSignalComboViewer.getCombo().getText());
			}
		});
		FunctionsHelper.addChannelsSelectionButton(paramContainer, "...", referenceSignalComboViewer, signalsContentProvider);
		
		// By default, the reference signal is the signal of the markers group
		markersComboViewer.addSelectionChangedListener(event -> {
			if(!"".equals(referenceSignalComboViewer.getCombo().getText())) return;
			Object element = ((IStructuredSelection)event.getSelection()).getFirstElement();
			if(element instanceof Channel && ((Channel)element).getParentChannel() != null) {
				referenceSignalComboViewer.setSelection(new StructuredSelection(((Channel)element).getParentChannel()));
			}
		});
		
		// Interpolation, duplicates and angular values
		Group interpolationGroup = new Group(paramContainer, SWT.NONE);
		interpolationGroup.setText(FunctionsMessages.SFMInterpolationGroupLabel);
		interpolationGroup.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 3, 1));
		interpolationGroup.setLayout(new GridLayout(2, false));
		
		Label infoLabel = new Label(interpolationGroup, SWT.WRAP);
		GridData infoGridData = new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1);
		infoGridData.widthHint = 400;
		infoLabel.setLayoutData(infoGridData);
		infoLabel.setText(FunctionsMessages.SFMInfoLabel);
		
		createChoiceCombo(interpolationGroup, FunctionsMessages.SFMInterpolationLabel, interpolationKey, interpolationModes, 
				new String[] {FunctionsMessages.SFMInterpolationConstant, FunctionsMessages.SFMInterpolationLinear, FunctionsMessages.SFMInterpolationQuadratic});
		createChoiceCombo(interpolationGroup, FunctionsMessages.SFMDuplicatesLabel, duplicatesKey, duplicatesModes, 
				new String[] {FunctionsMessages.SFMDuplicatesMean, FunctionsMessages.SFMDuplicatesFirst, FunctionsMessages.SFMDuplicatesLast});
		
		// Angular values and period
		new Label(interpolationGroup, SWT.NONE);
		Button angularButton = new Button(interpolationGroup, SWT.CHECK);
		angularButton.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		angularButton.setText(FunctionsMessages.SFMAngularLabel);
		angularButton.setSelection(Boolean.parseBoolean(getProperty(angularKey, "false")));
		Label periodLabel = new Label(interpolationGroup, SWT.NONE);
		periodLabel.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));
		periodLabel.setText(FunctionsMessages.SFMPeriodLabel);
		Text periodText = new Text(interpolationGroup, SWT.BORDER);
		periodText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		periodText.setText(getProperty(periodKey, defaultPeriod));
		periodText.setEnabled(angularButton.getSelection());
		periodText.addModifyListener(new ModifyListener() {
			@Override
			public void modifyText(ModifyEvent e) {
				SignalFromMarkers.this.functionalBlockConfigurationDialog.setErrorMessage(null);
				if(isStrictlyPositiveNumber(periodText.getText())) getTransientProperties().put(periodKey, periodText.getText().trim());
				else {
					String message = NLS.bind(FunctionsMessages.SFMPeriodNotValidLabel, periodText.getText());
					SignalFromMarkers.this.functionalBlockConfigurationDialog.setErrorMessage(message);
				}
			}
		});
		angularButton.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				getTransientProperties().put(angularKey, String.valueOf(angularButton.getSelection()));
				periodText.setEnabled(angularButton.getSelection());
			}
		});
		
		// Output signal suffix : markers group label when empty
		Label outputSignalSuffixLabel = new Label(paramContainer, SWT.NONE);
		outputSignalSuffixLabel.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));
		outputSignalSuffixLabel.setText(FunctionsMessages.OutputSignalSuffixLabel);
		Text outputSignalSuffixText = new Text(paramContainer, SWT.BORDER);
		outputSignalSuffixText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		outputSignalSuffixText.setMessage(FunctionsMessages.SFMSuffixHint);
		outputSignalSuffixText.setText(getProperty(outputSignalSuffixKey, ""));
		outputSignalSuffixText.addModifyListener(new ModifyListener() {
			@Override
			public void modifyText(ModifyEvent e) {
				SignalFromMarkers.this.functionalBlockConfigurationDialog.setErrorMessage(null);
				// Suffix is appended to a channel name : only letters, digits and underscores are allowed
				Matcher matcher = Pattern.compile("^[a-zA-Z0-9_]*$").matcher(outputSignalSuffixText.getText());
				if(matcher.matches()) getTransientProperties().put(outputSignalSuffixKey, outputSignalSuffixText.getText());
				else {
					String message = NLS.bind(FunctionsMessages.OutputSignalSuffixNotValidLabel, outputSignalSuffixText.getText());
					SignalFromMarkers.this.functionalBlockConfigurationDialog.setErrorMessage(message);
				}
			}
		});
		
		addCommentField(paramContainer, 2, context);
		
		return paramContainer;
	}
	
	/*
	 * Creates a label and a read only combo whose items are itemsLabels : the selected value is stored in key.
	 */
	private void createChoiceCombo(Composite parent, String labelText, String key, String[] values, String[] itemsLabels) {
		Label label = new Label(parent, SWT.NONE);
		label.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));
		label.setText(labelText);
		Combo combo = new Combo(parent, SWT.READ_ONLY);
		combo.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		combo.setItems(itemsLabels);
		combo.select(Math.max(0, Arrays.asList(values).indexOf(getProperty(key, values[0]))));
		combo.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				getTransientProperties().put(key, values[combo.getSelectionIndex()]);
			}
		});
	}
	
	/*
	 * Returns true if text is a number strictly greater than zero.
	 */
	private static boolean isStrictlyPositiveNumber(String text) {
		try {
			return Double.parseDouble(text.trim()) > 0;
		} catch (NumberFormatException e) {
			return false;
		}
	}
	
	/*
	 * Returns value if it is one of values, the first value otherwise.
	 */
	private static String checkValue(String value, String[] values) {
		return Arrays.asList(values).contains(value) ? value : values[0];
	}
	
	/*
	 * Selects the channel named channelName in the combo viewer, 
	 * or shows a blocking message in the dialog if it cannot be found.
	 */
	private void selectChannel(ComboViewer comboViewer, String channelName) {
		Channel channel = MathEngineFactory.getMathEngine().getChannelFromName(SelectedExprimentContributionItem.selectedExperiment, channelName);
		if(channel != null) comboViewer.setSelection(new StructuredSelection(channel));
		else {
			String message = NLS.bind(DocometreMessages.ImpossibleToFindChannelTitle, channelName);
			Activator.logErrorMessage(message);
			functionalBlockConfigurationDialog.setErrorMessage(DocometreMessages.FunctionalBlockConfigurationDialogBlockingMessage);
		}
	}
	
	@Override
	public String getCode(Object context, Object step, Object...objects) {
		if(!isActivated()) return GenericFunction.getCommentedCode(this, context);
		
		String code = FunctionFactory.getProperty(context, functionFileName, FUNCTION_CODE);
		
		String trialsList = getProperty(trialsListKey, "");
		trialsList = FunctionsHelper.createTrialsListHelper(trialsList);
		String sourceMarkers = getProperty(sourceMarkersKey, "");
		String referenceSignal = getProperty(referenceSignalKey, "");
		// Markers group full name is "<signal full name>.MarkersGroup_<label>" : the label is the default suffix
		String suffix = getProperty(outputSignalSuffixKey, "");
		int markersGroupIndex = sourceMarkers.lastIndexOf(".MarkersGroup_");
		if("".equals(suffix) && markersGroupIndex > 0) suffix = sourceMarkers.substring(markersGroupIndex + ".MarkersGroup_".length());
		String outputSignal = referenceSignal + suffix;
		String interpolationMode = checkValue(getProperty(interpolationKey, interpolationModes[0]), interpolationModes);
		String duplicatesMode = checkValue(getProperty(duplicatesKey, duplicatesModes[0]), duplicatesModes);
		String angular = String.valueOf(Boolean.parseBoolean(getProperty(angularKey, "false")));
		String period = getProperty(periodKey, defaultPeriod);
		if(!isStrictlyPositiveNumber(period)) period = defaultPeriod;
		
		code = code.replaceAll(trialsListKey, trialsList).replaceAll(interpolationKey, interpolationMode).replaceAll(duplicatesKey, duplicatesMode);
		code = code.replaceAll(angularKey, angular).replaceAll(periodKey, period);
		code = code.replaceAll(sourceMarkersKey, sourceMarkers);
		code = code.replaceAll(referenceSignalKey, referenceSignal).replaceAll(outputSignalSuffixKey, outputSignal);
		
		return code + "\n";
	}
	
	@Override
	public Block clone() {
		SignalFromMarkers function = new SignalFromMarkers();
		super.clone(function);
		return function;
	}

}
