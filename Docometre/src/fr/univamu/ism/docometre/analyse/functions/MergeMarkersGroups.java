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
 * Merge markers groups function : for each selected trial, the markers of two markers groups are merged 
 * into a new markers group, sorted by time. The original markers groups are not modified.
 * A marker of the second group is a duplicate when it is within the tolerance (seconds) of an unused marker 
 * of the first group (the nearest one is chosen). Duplicates can be kept both, replaced by the first group 
 * marker, or replaced by their mean (time and value).
 */
public class MergeMarkersGroups extends GenericFunction {
	
	private static final long serialVersionUID = 1L;
	
	public static final String functionFileName = "MERGE_MARKERS_GROUPS.FUN";
	
	// Keys are also the placeholders replaced in the function code : 
	// none of them must be a substring of another one or of the code itself
	private static final String trialsListKey = "trialsList";
	private static final String inputSignalKey = "inputSignal";
	private static final String firstMarkersKey = "firstMarkers";
	private static final String secondMarkersKey = "secondMarkers";
	private static final String mergedLabelKey = "mergedLabel";
	private static final String toleranceKey = "mergeTolerance";
	private static final String duplicatesKey = "duplicatesMode";
	
	// Duplicates modes : values replaced in the function code, in the order of the combo items
	private static final String[] duplicatesModes = new String[] {"KeepBoth", "KeepFirst", "Mean"};
	
	private static final String defaultLabel = "Merged";
	private static final String defaultTolerance = "0";
	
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
				MergeMarkersGroups.this.functionalBlockConfigurationDialog.setErrorMessage(null);
				String regExp = "^(?!([ \\d]*-){2})\\d+(?: *[-,:;] *\\d+)*$";
				Matcher matcher = Pattern.compile(regExp).matcher(trialsListText.getText());
				if(matcher.matches()) {
					getTransientProperties().put(trialsListKey, trialsListText.getText());
					GenericFunction.lastTrialsList = trialsListText.getText();
				} else {
					String message = NLS.bind(FunctionsMessages.TrialsListNotValidLabel, trialsListText.getText());
					MergeMarkersGroups.this.functionalBlockConfigurationDialog.setErrorMessage(message);
				}
			}
		});
		
		// Markers groups to merge and duplicates handling
		Group markersGroup = new Group(paramContainer, SWT.NONE);
		markersGroup.setText(FunctionsMessages.MergeMarkersGroupLabel);
		markersGroup.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 3, 1));
		markersGroup.setLayout(new GridLayout(3, false));
		
		Label infoLabel = new Label(markersGroup, SWT.WRAP);
		GridData infoGridData = new GridData(SWT.FILL, SWT.CENTER, true, false, 3, 1);
		infoGridData.widthHint = 400;
		infoLabel.setLayoutData(infoGridData);
		infoLabel.setText(FunctionsMessages.MergeInfoLabel);
		
		ComboViewer firstMarkersComboViewer = createMarkersSelection(markersGroup, FunctionsMessages.MergeFirstMarkersLabel, firstMarkersKey);
		createMarkersSelection(markersGroup, FunctionsMessages.MergeSecondMarkersLabel, secondMarkersKey);
		
		// Duplicates tolerance in seconds
		Label toleranceLabel = new Label(markersGroup, SWT.NONE);
		toleranceLabel.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));
		toleranceLabel.setText(FunctionsMessages.MergeToleranceLabel);
		Text toleranceText = new Text(markersGroup, SWT.BORDER);
		toleranceText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		toleranceText.setText(getProperty(toleranceKey, defaultTolerance));
		toleranceText.addModifyListener(new ModifyListener() {
			@Override
			public void modifyText(ModifyEvent e) {
				MergeMarkersGroups.this.functionalBlockConfigurationDialog.setErrorMessage(null);
				if(isPositiveNumber(toleranceText.getText())) getTransientProperties().put(toleranceKey, toleranceText.getText().trim());
				else {
					String message = NLS.bind(FunctionsMessages.MergeToleranceNotValidLabel, toleranceText.getText());
					MergeMarkersGroups.this.functionalBlockConfigurationDialog.setErrorMessage(message);
				}
			}
		});
		
		// Duplicates mode
		Label duplicatesLabel = new Label(markersGroup, SWT.NONE);
		duplicatesLabel.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));
		duplicatesLabel.setText(FunctionsMessages.MergeDuplicatesLabel);
		Combo duplicatesCombo = new Combo(markersGroup, SWT.READ_ONLY);
		duplicatesCombo.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		duplicatesCombo.setItems(new String[] {FunctionsMessages.MergeDuplicatesKeepBoth, FunctionsMessages.MergeDuplicatesKeepFirst, FunctionsMessages.MergeDuplicatesMean});
		duplicatesCombo.select(Math.max(0, Arrays.asList(duplicatesModes).indexOf(getProperty(duplicatesKey, duplicatesModes[0]))));
		duplicatesCombo.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				getTransientProperties().put(duplicatesKey, duplicatesModes[duplicatesCombo.getSelectionIndex()]);
			}
		});
		
		// Signal in which the merged markers group is placed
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
				MergeMarkersGroups.this.functionalBlockConfigurationDialog.setErrorMessage(null);
				getTransientProperties().put(inputSignalKey, inputSignalComboViewer.getCombo().getText());
			}
		});
		FunctionsHelper.addChannelsSelectionButton(paramContainer, "...", inputSignalComboViewer, signalsContentProvider);
		
		// By default, the merged markers group is placed in the signal of the first markers group
		firstMarkersComboViewer.addSelectionChangedListener(event -> {
			if(!"".equals(inputSignalComboViewer.getCombo().getText())) return;
			Object element = ((IStructuredSelection)event.getSelection()).getFirstElement();
			if(element instanceof Channel && ((Channel)element).getParentChannel() != null) {
				inputSignalComboViewer.setSelection(new StructuredSelection(((Channel)element).getParentChannel()));
			}
		});
		
		// Merged markers group label
		Label mergedLabelLabel = new Label(paramContainer, SWT.NONE);
		mergedLabelLabel.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));
		mergedLabelLabel.setText(FunctionsMessages.MergedLabelLabel);
		Text mergedLabelText = new Text(paramContainer, SWT.BORDER);
		mergedLabelText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));
		mergedLabelText.setText(getProperty(mergedLabelKey, defaultLabel));
		mergedLabelText.addModifyListener(new ModifyListener() {
			@Override
			public void modifyText(ModifyEvent e) {
				MergeMarkersGroups.this.functionalBlockConfigurationDialog.setErrorMessage(null);
				// Label is used in channel names : a letter followed by letters, digits or underscores
				Matcher matcher = Pattern.compile("^[a-zA-Z][a-zA-Z0-9_]*$").matcher(mergedLabelText.getText());
				if(matcher.matches()) getTransientProperties().put(mergedLabelKey, mergedLabelText.getText());
				else {
					String message = NLS.bind(FunctionsMessages.LabelNotValidLabel, mergedLabelText.getText());
					MergeMarkersGroups.this.functionalBlockConfigurationDialog.setErrorMessage(message);
				}
			}
		});
		
		addCommentField(paramContainer, 2, context);
		
		return paramContainer;
	}
	
	/*
	 * Returns true if text is a number greater than or equal to zero.
	 */
	private static boolean isPositiveNumber(String text) {
		try {
			return Double.parseDouble(text.trim()) >= 0;
		} catch (NumberFormatException e) {
			return false;
		}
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
				MergeMarkersGroups.this.functionalBlockConfigurationDialog.setErrorMessage(null);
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
		String inputSignal = getProperty(inputSignalKey, "");
		String firstMarkers = getProperty(firstMarkersKey, "");
		String secondMarkers = getProperty(secondMarkersKey, "");
		String mergedLabel = getProperty(mergedLabelKey, defaultLabel);
		String tolerance = getProperty(toleranceKey, defaultTolerance);
		if(!isPositiveNumber(tolerance)) tolerance = defaultTolerance;
		String duplicatesMode = getProperty(duplicatesKey, duplicatesModes[0]);
		if(!Arrays.asList(duplicatesModes).contains(duplicatesMode)) duplicatesMode = duplicatesModes[0];
		
		code = code.replaceAll(trialsListKey, trialsList).replaceAll(duplicatesKey, duplicatesMode).replaceAll(toleranceKey, tolerance);
		code = code.replaceAll(firstMarkersKey, firstMarkers).replaceAll(secondMarkersKey, secondMarkers);
		code = code.replaceAll(inputSignalKey, inputSignal).replaceAll(mergedLabelKey, mergedLabel);
		
		return code + "\n";
	}
	
	@Override
	public Block clone() {
		MergeMarkersGroups function = new MergeMarkersGroups();
		super.clone(function);
		return function;
	}

}
