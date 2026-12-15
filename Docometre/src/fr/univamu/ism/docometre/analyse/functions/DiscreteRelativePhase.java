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
 * Discrete Relative Phase (DRP) function : for each selected trial and each cycle of the reference 
 * markers group A (from one A event to the next one), one unused event of markers group B gives the 
 * phase 360 * (tB - tA) / period. Three conventions are available :
 *  - Folded (default) : first B event in [tA, tA + period[, phase folded into [0, 180] (360 - phase above 180),
 *  - Forward : first B event in [tA, tA + period[, phase in [0, 360[,
 *  - Centered : nearest B event in [tA - period/2, tA + period/2[, phase in [-180, 180[.
 * Circular statistics are computed on raw phases, then the mean is expressed in the chosen convention.
 * Results are placed in a signal : 
 *  - a markers group "label" with one marker per cycle [trial, time of the A event, phase in degrees],
 *  - three features per trial : "label_Mean" (circular mean, degrees), "label_SD" (circular standard 
 *    deviation, degrees) and "label_N" (number of cycles). Trials that are not computed are set to NaN.
 * A signal can then be built from the markers group with the MarkersToSignal function.
 */
public class DiscreteRelativePhase extends GenericFunction {
	
	private static final long serialVersionUID = 1L;
	
	public static final String functionFileName = "DISCRETE_RELATIVE_PHASE.FUN";
	
	// Keys are also the placeholders replaced in the function code : 
	// none of them must be a substring of another one or of the code itself
	private static final String trialsListKey = "trialsList";
	private static final String inputSignalKey = "inputSignal";
	private static final String referenceMarkersKey = "referenceMarkers";
	private static final String otherMarkersKey = "otherMarkers";
	private static final String drpLabelKey = "drpLabel";
	private static final String conventionKey = "drpConvention";
	
	// Phase conventions : values replaced in the function code, in the order of the combo items
	private static final String[] conventions = new String[] {"Folded", "Forward", "Centered"};
	
	private static final String defaultLabel = "DRP";
	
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
				DiscreteRelativePhase.this.functionalBlockConfigurationDialog.setErrorMessage(null);
				String regExp = "^(?!([ \\d]*-){2})\\d+(?: *[-,:;] *\\d+)*$";
				Matcher matcher = Pattern.compile(regExp).matcher(trialsListText.getText());
				if(matcher.matches()) {
					getTransientProperties().put(trialsListKey, trialsListText.getText());
					GenericFunction.lastTrialsList = trialsListText.getText();
				} else {
					String message = NLS.bind(FunctionsMessages.TrialsListNotValidLabel, trialsListText.getText());
					DiscreteRelativePhase.this.functionalBlockConfigurationDialog.setErrorMessage(message);
				}
			}
		});
		
		// Events : reference markers group A and markers group B
		Group eventsGroup = new Group(paramContainer, SWT.NONE);
		eventsGroup.setText(FunctionsMessages.DRPEventsGroupLabel);
		eventsGroup.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 3, 1));
		eventsGroup.setLayout(new GridLayout(3, false));
		
		Label eventsInfoLabel = new Label(eventsGroup, SWT.WRAP);
		GridData eventsInfoGridData = new GridData(SWT.FILL, SWT.CENTER, true, false, 3, 1);
		eventsInfoGridData.widthHint = 400;
		eventsInfoLabel.setLayoutData(eventsInfoGridData);
		eventsInfoLabel.setText(FunctionsMessages.DRPEventsInfoLabel);
		
		ComboViewer referenceMarkersComboViewer = createMarkersSelection(eventsGroup, FunctionsMessages.DRPReferenceMarkersLabel, referenceMarkersKey);
		createMarkersSelection(eventsGroup, FunctionsMessages.DRPOtherMarkersLabel, otherMarkersKey);
		
		// Phase convention
		Label conventionLabel = new Label(eventsGroup, SWT.NONE);
		conventionLabel.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));
		conventionLabel.setText(FunctionsMessages.DRPConventionLabel);
		Combo conventionCombo = new Combo(eventsGroup, SWT.READ_ONLY);
		conventionCombo.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		conventionCombo.setItems(FunctionsMessages.DRPConventionFolded, FunctionsMessages.DRPConventionForward, FunctionsMessages.DRPConventionCentered);
		conventionCombo.select(Math.max(0, Arrays.asList(conventions).indexOf(getProperty(conventionKey, conventions[0]))));
		conventionCombo.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				getTransientProperties().put(conventionKey, conventions[conventionCombo.getSelectionIndex()]);
			}
		});
		
		// Signal in which results are placed
		Label inputSignalLabel = new Label(paramContainer, SWT.NONE);
		inputSignalLabel.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));
		inputSignalLabel.setText(FunctionsMessages.PlaceFeatureInSignalLabel);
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
				DiscreteRelativePhase.this.functionalBlockConfigurationDialog.setErrorMessage(null);
				getTransientProperties().put(inputSignalKey, inputSignalComboViewer.getCombo().getText());
			}
		});
		FunctionsHelper.addChannelsSelectionButton(paramContainer, "...", inputSignalComboViewer, signalsContentProvider);
		
		// By default, results are placed in the signal of the reference markers group
		referenceMarkersComboViewer.addSelectionChangedListener(event -> {
			if(!"".equals(inputSignalComboViewer.getCombo().getText())) return;
			Object element = ((IStructuredSelection)event.getSelection()).getFirstElement();
			if(element instanceof Channel && ((Channel)element).getParentChannel() != null) {
				inputSignalComboViewer.setSelection(new StructuredSelection(((Channel)element).getParentChannel()));
			}
		});
		
		// Results label : markers group label and features labels prefix
		Label drpLabelLabel = new Label(paramContainer, SWT.NONE);
		drpLabelLabel.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));
		drpLabelLabel.setText(FunctionsMessages.DRPResultsLabel);
		Text drpLabelText = new Text(paramContainer, SWT.BORDER);
		drpLabelText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		value  = getProperty(drpLabelKey, defaultLabel);
		drpLabelText.setText(value);
		drpLabelText.addModifyListener(new ModifyListener() {
			@Override
			public void modifyText(ModifyEvent e) {
				DiscreteRelativePhase.this.functionalBlockConfigurationDialog.setErrorMessage(null);
				// Label is used in channel names : a letter followed by letters, digits or underscores
				Matcher matcher = Pattern.compile("^[a-zA-Z][a-zA-Z0-9_]*$").matcher(drpLabelText.getText());
				if(matcher.matches()) getTransientProperties().put(drpLabelKey, drpLabelText.getText());
				else {
					String message = NLS.bind(FunctionsMessages.LabelNotValidLabel, drpLabelText.getText());
					DiscreteRelativePhase.this.functionalBlockConfigurationDialog.setErrorMessage(message);
				}
			}
		});
		
		// Explains which markers group and features are created
		Label resultsInfoLabel = new Label(paramContainer, SWT.WRAP);
		GridData resultsInfoGridData = new GridData(SWT.FILL, SWT.CENTER, true, false, 3, 1);
		resultsInfoGridData.widthHint = 400;
		resultsInfoLabel.setLayoutData(resultsInfoGridData);
		resultsInfoLabel.setText(FunctionsMessages.DRPResultsInfoLabel);
		
		addCommentField(paramContainer, 2, context);
		
		return paramContainer;
	}
	
	/*
	 * Creates the label, the combo and the selection button for one markers group.
	 * Only markers groups are available.
	 */
	private ComboViewer createMarkersSelection(Composite parent, String labelText, String key) {
		Label markersLabel = new Label(parent, SWT.NONE);
		markersLabel.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));
		markersLabel.setText(labelText);
		ComboViewer markersComboViewer = new ComboViewer(parent, SWT.BORDER);
		markersComboViewer.getCombo().setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		String value = getProperty(key, "");
		markersComboViewer.getCombo().setText(value);
		ChannelsContentProvider markersContentProvider = new ChannelsContentProvider(false, false, false, true, false, false, false);
		markersComboViewer.setContentProvider(markersContentProvider);
		markersComboViewer.setLabelProvider(FunctionsHelper.createTextProvider());
		markersComboViewer.setInput(SelectedExprimentContributionItem.selectedExperiment);
		selectChannel(markersComboViewer, value);
		markersComboViewer.getCombo().addModifyListener(new ModifyListener() {
			@Override
			public void modifyText(ModifyEvent e) {
				DiscreteRelativePhase.this.functionalBlockConfigurationDialog.setErrorMessage(null);
				getTransientProperties().put(key, markersComboViewer.getCombo().getText());
			}
		});
		FunctionsHelper.addChannelsSelectionButton(parent, "...", markersComboViewer, markersContentProvider);
		return markersComboViewer;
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
		String referenceMarkers = getProperty(referenceMarkersKey, "");
		String otherMarkers = getProperty(otherMarkersKey, "");
		String inputSignal = getProperty(inputSignalKey, "");
		String drpLabel = getProperty(drpLabelKey, defaultLabel);
		String convention = getProperty(conventionKey, conventions[0]);
		if(!Arrays.asList(conventions).contains(convention)) convention = conventions[0];
		
		code = code.replaceAll(conventionKey, convention).replaceAll(trialsListKey, trialsList);
		code = code.replaceAll(referenceMarkersKey, referenceMarkers).replaceAll(otherMarkersKey, otherMarkers);
		code = code.replaceAll(inputSignalKey, inputSignal).replaceAll(drpLabelKey, drpLabel);
		
		return code + "\n";
	}
	
	@Override
	public Block clone() {
		DiscreteRelativePhase function = new DiscreteRelativePhase();
		super.clone(function);
		return function;
	}

}
