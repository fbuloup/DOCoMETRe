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

import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.jface.viewers.ComboViewer;
import org.eclipse.jface.viewers.LabelProvider;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.ModifyEvent;
import org.eclipse.swt.events.ModifyListener;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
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
 * Rebase function : creates a new signal in which, for each selected trial, 
 * the mean of the input signal computed over a time window is removed from the whole trial.
 * The time window is defined by two bounds, each one being the beginning (From_Beginning) 
 * or the end (To_End) of the trial, a front cut, an end cut or a markers group.
 * The output signal name is the input signal name followed by a suffix ("REB" by default).
 */
public class Rebase extends GenericFunction {
	
	private static final long serialVersionUID = 1L;
	
	public static final String functionFileName = "REBASE.FUN";
	
	// Keys are also the placeholders replaced in the function code : 
	// none of them must be a substring of another one or of the code itself
	private static final String trialsListKey = "trialsList";
	private static final String inputSignalKey = "inputSignal";
	private static final String fromMarkerKey = "fromMarker";
	private static final String toMarkerKey = "toMarker";
	private static final String outputSignalSuffixKey = "outputSignal";
	
	private static final String defaultSuffix = "REB";
	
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
				Rebase.this.functionalBlockConfigurationDialog.setErrorMessage(null);
				String regExp = "^(?!([ \\d]*-){2})\\d+(?: *[-,:;] *\\d+)*$";
				Matcher matcher = Pattern.compile(regExp).matcher(trialsListText.getText());
				if(matcher.matches()) {
					getTransientProperties().put(trialsListKey, trialsListText.getText());
					GenericFunction.lastTrialsList = trialsListText.getText();
				} else {
					String message = NLS.bind(FunctionsMessages.TrialsListNotValidLabel, trialsListText.getText());
					Rebase.this.functionalBlockConfigurationDialog.setErrorMessage(message);
				}
			}
		});
		
		// Input signal
		Label inputSignalLabel = new Label(paramContainer, SWT.NONE);
		inputSignalLabel.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));
		inputSignalLabel.setText(FunctionsMessages.InputSignalLabel);
		ComboViewer inputSignalComboViewer = new ComboViewer(paramContainer, SWT.BORDER);
		inputSignalComboViewer.getCombo().setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		value  = getProperty(inputSignalKey, "");
		inputSignalComboViewer.getCombo().setText(value);
		ChannelsContentProvider signalsContentProvider = new ChannelsContentProvider(true, false, false, false, false, false, false);
		inputSignalComboViewer.setContentProvider(signalsContentProvider);
		inputSignalComboViewer.setLabelProvider(LabelProvider.createTextProvider(new Function<Object, String>() {
			@Override
			public String apply(Object t) {
				if(!(t instanceof Channel)) return null;
				Channel channel = (Channel)t;
				if(channel.isSignal()) return channel.getFullName();
				return null;
			}
		}));
		inputSignalComboViewer.setInput(SelectedExprimentContributionItem.selectedExperiment);
		selectChannel(inputSignalComboViewer, value);
		inputSignalComboViewer.getCombo().addModifyListener(new ModifyListener() {
			@Override
			public void modifyText(ModifyEvent e) {
				Rebase.this.functionalBlockConfigurationDialog.setErrorMessage(null);
				getTransientProperties().put(inputSignalKey, inputSignalComboViewer.getCombo().getText());
			}
		});
		FunctionsHelper.addChannelsSelectionButton(paramContainer, "...", inputSignalComboViewer, signalsContentProvider);
		
		// Mean computation window
		Group windowGroup = new Group(paramContainer, SWT.NONE);
		windowGroup.setText(FunctionsMessages.RebaseWindowGroupLabel);
		windowGroup.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 3, 1));
		windowGroup.setLayout(new GridLayout(3, false));
		
		Label windowInfoLabel = new Label(windowGroup, SWT.WRAP);
		GridData windowInfoGridData = new GridData(SWT.FILL, SWT.CENTER, true, false, 3, 1);
		windowInfoGridData.widthHint = 400;
		windowInfoLabel.setLayoutData(windowInfoGridData);
		windowInfoLabel.setText(FunctionsMessages.RebaseWindowInfoLabel);
		
		// From : beginning, front cut, end cut or markers group
		createBoundSelection(windowGroup, FunctionsMessages.FromMarkerLabel, fromMarkerKey, Channel.fromBeginningChannel.getName());
		// To : end, front cut, end cut or markers group
		createBoundSelection(windowGroup, FunctionsMessages.ToMarkerLabel, toMarkerKey, Channel.toEndChannel.getName());
		
		// Output signal suffix
		Label outputSignalSuffixLabel = new Label(paramContainer, SWT.NONE);
		outputSignalSuffixLabel.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));
		outputSignalSuffixLabel.setText(FunctionsMessages.OutputSignalSuffixLabel);
		Text outputSignalSuffixText = new Text(paramContainer, SWT.BORDER);
		outputSignalSuffixText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		value  = getProperty(outputSignalSuffixKey, defaultSuffix);
		outputSignalSuffixText.setText(value);
		outputSignalSuffixText.addModifyListener(new ModifyListener() {
			@Override
			public void modifyText(ModifyEvent e) {
				Rebase.this.functionalBlockConfigurationDialog.setErrorMessage(null);
				// Suffix is appended to a channel name : only letters, digits and underscores are allowed
				Matcher matcher = Pattern.compile("^[a-zA-Z0-9_]+$").matcher(outputSignalSuffixText.getText());
				if(matcher.matches()) getTransientProperties().put(outputSignalSuffixKey, outputSignalSuffixText.getText());
				else {
					String message = NLS.bind(FunctionsMessages.OutputSignalSuffixNotValidLabel, outputSignalSuffixText.getText());
					Rebase.this.functionalBlockConfigurationDialog.setErrorMessage(message);
				}
			}
		});
		
		addCommentField(paramContainer, 2, context);
		
		return paramContainer;
	}
	
	/*
	 * Creates the label, the combo and the selection button for one bound of the mean computation window.
	 * Available bounds are From_Beginning, To_End, front cuts, end cuts and markers groups.
	 */
	private void createBoundSelection(Composite parent, String labelText, String key, String defaultValue) {
		Label boundLabel = new Label(parent, SWT.NONE);
		boundLabel.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));
		boundLabel.setText(labelText);
		ComboViewer boundComboViewer = new ComboViewer(parent, SWT.BORDER);
		boundComboViewer.getCombo().setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		String value = getProperty(key, defaultValue);
		boundComboViewer.getCombo().setText(value);
		ChannelsContentProvider boundsContentProvider = new ChannelsContentProvider(false, false, false, true, false, true, true);
		boundComboViewer.setContentProvider(boundsContentProvider);
		boundComboViewer.setLabelProvider(FunctionsHelper.createTextProvider());
		boundComboViewer.setInput(SelectedExprimentContributionItem.selectedExperiment);
		selectChannel(boundComboViewer, value);
		boundComboViewer.getCombo().addModifyListener(new ModifyListener() {
			@Override
			public void modifyText(ModifyEvent e) {
				Rebase.this.functionalBlockConfigurationDialog.setErrorMessage(null);
				getTransientProperties().put(key, boundComboViewer.getCombo().getText());
			}
		});
		FunctionsHelper.addChannelsSelectionButton(parent, "...", boundComboViewer, boundsContentProvider);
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
		String inputSignal = getProperty(inputSignalKey, "");
		String fromMarker = getProperty(fromMarkerKey, Channel.fromBeginningChannel.getName());
		String toMarker = getProperty(toMarkerKey, Channel.toEndChannel.getName());
		String outputSignal = inputSignal + getProperty(outputSignalSuffixKey, defaultSuffix);
		
		code = code.replaceAll(trialsListKey, trialsList);
		code = code.replaceAll(fromMarkerKey, fromMarker).replaceAll(toMarkerKey, toMarker);
		code = code.replaceAll(inputSignalKey, inputSignal).replaceAll(outputSignalSuffixKey, outputSignal);
		
		return code + "\n";
	}
	
	@Override
	public Block clone() {
		Rebase function = new Rebase();
		super.clone(function);
		return function;
	}

}
