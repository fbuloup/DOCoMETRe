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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.InputDialog;
import org.eclipse.jface.dialogs.IMessageProvider;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.TitleAreaDialog;
import org.eclipse.jface.viewers.ArrayContentProvider;
import org.eclipse.jface.viewers.ComboViewer;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.viewers.LabelProvider;
import org.eclipse.jface.viewers.ListViewer;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.SashForm;
import org.eclipse.swt.events.KeyAdapter;
import org.eclipse.swt.events.KeyEvent;
import org.eclipse.swt.events.MenuAdapter;
import org.eclipse.swt.events.MenuEvent;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Menu;
import org.eclipse.swt.widgets.MenuItem;
import org.eclipse.swt.widgets.Shell;

import fr.univamu.ism.docometre.Activator;
import fr.univamu.ism.docometre.DocometreApplication;
import fr.univamu.ism.docometre.DocometreMessages;
import fr.univamu.ism.docometre.ResourceProperties;
import fr.univamu.ism.docometre.ResourceType;
import fr.univamu.ism.docometre.chartxyz.Curve1DData;
import fr.univamu.ism.docometre.chartxyz.GLChart1D;
import fr.univamu.ism.docometre.dacqsystems.Process;
import fr.univamu.ism.docometre.dacqsystems.StimulusPaths;
import fr.univamu.ism.docometre.dacqsystems.functions.StimulusFunction.Stimulus;
import fr.univamu.ism.docometre.preferences.GeneralPreferenceConstants;
import fr.univamu.ism.nswtchart.Window;
import fr.univamu.ism.nswtchart.XYSWTChart;
import fr.univamu.ism.nswtchart.XYSWTSerie;

/**
 * Modal dialog of the stimuli of a stimulus block (see StimulusFunction) : the outputs of the stimuli
 * are listed on the left, the curves of the selected ones are displayed in the chart. All the outputs
 * are selected when the dialog is opened.
 * 
 * An output declared as stimulus in the DACQ configuration and not yet in the list can be added
 * (combo and Add button above the list) : it has the sample frequency of its channel but no sample
 * yet, so no curve. Outputs are removed with the context menu of the list (or the Delete key) : they
 * can then be added again.
 * 
 * The signal of an analog or digital output is modified with the Modify item of the context menu of the
 * list or with a double click on the output (see StimulusModifyDialog) : only its curve changes. This
 * dialog is modeless : the selection of the list and the zoom of the chart can be changed while it is 
 * open. Only one is opened : Modify on another output makes it modify this output (it is opened again
 * if the kind of output, analog or digital, changes).
 * 
 * The zoom applied by the user to the chart is kept when the curves are updated (modification of a 
 * signal, change of the selection).
 * 
 * The Save button (enabled when signals have been modified) saves the modified signals in a folder at
 * the root of the experiment ("Stimulus" by default), as files <channel name>.samples : the folder is
 * created if needed and existing files are overwritten. The files of the saved signals become those of
 * their stimuli. Closing the editor while modified signals are not saved must be confirmed.
 * 
 * When the editor is closed, getStimuli() gives the stimuli of the block : outputs of the list with
 * their files (outputs added without saved file are not stimuli).
 * 
 * The chart depends on the charts library chosen in the preferences, as for the samples files
 * editors : chartxyz chart (OpenGL) with "SWT + OpenGL v2", SWT chart otherwise (there is no 
 * OpenGL v1 chart for signals which are not acquired in real time).
 */
public class StimulusEditorDialog extends TitleAreaDialog {
	
	/*
	 * Samples of the file of a stimulus, read when the dialog is created
	 */
	private static final class StimulusSignal {
		
		private String name;
		private Stimulus stimulus;
		private double sampleFrequency;
		private float[] values;
		private String error;
		private RGB rgb;
		// Modified since its file was read or saved
		private boolean modified;
		// Added in the editor (no file until it is saved)
		private boolean added;
		
		/* Duration of the signal (s) */
		private double getDuration() {
			return values == null ? 0 : values.length / sampleFrequency;
		}
		
		/* Can be displayed in the chart : the curves of the OpenGL charts need at least two values */
		private boolean isDisplayable() {
			return values != null && values.length >= 2;
		}
		
	}
	
	private Process process;
	// Outputs declared as stimulus in the DACQ configuration
	private String[] outputsProposal;
	private List<StimulusSignal> signals = new ArrayList<>();
	// Color of the next created signal : a color is never given twice
	private int nextColorIndex;
	private ComboViewer outputsComboViewer;
	private Button addOutputButton;
	private ListViewer outputsListViewer;
	// One of these two charts, depending on the preferences
	private XYSWTChart swtChart;
	private GLChart1D glChart;
	// View of the OpenGL chart changed by the user (zoom, wheel, pan), null for the initial view. 
	// Abscissas in s since the first sample. Set by the rendering thread.
	private volatile double[] glUserView;
	// Window of the SWT chart computed from the curves : another window is a zoom of the user
	private Window automaticSWTWindow;
	// Folder of the experiment where the signals are saved, the last one by default
	private static final String DEFAULT_SAVE_FOLDER = "Stimulus";
	private static final int SAVE_ID = IDialogConstants.CLIENT_ID + 1;
	private String saveFolder = DEFAULT_SAVE_FOLDER;
	// Dialog modifying the signal of an output, null if not opened
	private StimulusModifyDialog modifyDialog;
	private StimulusSignal modifiedSignal;

	/**
	 * @param stimuli stimuli of the block, with absolute files paths
	 * @param outputsProposal outputs declared as stimulus in the DACQ configuration
	 */
	public StimulusEditorDialog(Shell parentShell, Process process, List<Stimulus> stimuli, String[] outputsProposal) {
		super(parentShell);
		this.process = process;
		this.outputsProposal = outputsProposal == null ? new String[0] : outputsProposal;
		loadSignals(stimuli);
	}
	
	@Override
	protected void configureShell(Shell newShell) {
		super.configureShell(newShell);
		newShell.setText(DocometreMessages.StimulusEditorDialogTitle);
	}
	
	@Override
	protected boolean isResizable() {
		return true;
	}
	
	@Override
	protected Point getInitialSize() {
		return new Point(1000, 650);
	}
	
	/*
	 * Reads the samples files of the stimuli (32 bits floats, little endian, as ADWinChannel)
	 */
	private void loadSignals(List<Stimulus> stimuli) {
		for (int i = 0; i < stimuli.size(); i++) {
			Stimulus stimulus = stimuli.get(i);
			StimulusSignal signal = createSignal(stimulus, i + 1);
			try {
				byte[] bytes = Files.readAllBytes(Paths.get(stimulus.getAbsolutePathToFile()));
				FloatBuffer floatBuffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer();
				signal.values = new float[floatBuffer.remaining()];
				floatBuffer.get(signal.values);
				if(!signal.isDisplayable()) signal.error = DocometreMessages.StimulusEditorNotEnoughSamples;
			} catch (IOException | RuntimeException e) {
				signal.values = null;
				signal.error = DocometreMessages.StimulusEditorFileNotRead;
				Activator.logErrorMessageWithCause(e);
			}
			signals.add(signal);
		}
	}
	
	/*
	 * Signal of this stimulus, without samples. Its name is unique in the list : it is the name of its curve
	 * in the chart. Its sample frequency is the one of its channel.
	 */
	private StimulusSignal createSignal(Stimulus stimulus, int number) {
		StimulusSignal signal = new StimulusSignal();
		signal.stimulus = stimulus;
		String name = stimulus.getOutput().isEmpty() ? NLS.bind(DocometreMessages.StimulusEditorUnknownOutput, number) : stimulus.getOutput();
		Set<String> names = new HashSet<>();
		for (StimulusSignal otherSignal : signals) names.add(otherSignal.name);
		String uniqueName = name;
		for (int i = 2; names.contains(uniqueName); i++) uniqueName = name + " (" + i + ")";
		signal.name = uniqueName;
		signal.rgb = DocometreApplication.getColor((byte) nextColorIndex++).getRGB();
		signal.sampleFrequency = StimulusFunction.getStimulusFrequency(process, stimulus.getOutput());
		return signal;
	}
	
	@Override
	protected Control createDialogArea(Composite parent) {
		setTitle(DocometreMessages.StimulusEditorDialogTitle);
		setMessage(DocometreMessages.StimulusEditorDialogMessage);
		
		Composite container = (Composite) super.createDialogArea(parent);
		
		SashForm sashForm = new SashForm(container, SWT.HORIZONTAL);
		sashForm.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		
		// Outputs of the stimuli
		Composite outputsContainer = new Composite(sashForm, SWT.NONE);
		GridLayout outputsLayout = new GridLayout(1, false);
		outputsLayout.marginRight = 0;
		outputsContainer.setLayout(outputsLayout);
		Label outputsLabel = new Label(outputsContainer, SWT.NONE);
		outputsLabel.setText(DocometreMessages.StimulusEditorOutputsLabel);
		
		// Outputs which can be added
		Composite addOutputContainer = new Composite(outputsContainer, SWT.NONE);
		addOutputContainer.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		GridLayout addOutputLayout = new GridLayout(2, false);
		addOutputLayout.marginWidth = 0;
		addOutputLayout.marginHeight = 0;
		addOutputContainer.setLayout(addOutputLayout);
		outputsComboViewer = new ComboViewer(addOutputContainer, SWT.READ_ONLY | SWT.BORDER);
		outputsComboViewer.getCombo().setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		outputsComboViewer.setContentProvider(ArrayContentProvider.getInstance());
		outputsComboViewer.setLabelProvider(new LabelProvider());
		outputsComboViewer.addSelectionChangedListener(event -> updateAddOutputButton());
		addOutputButton = new Button(addOutputContainer, SWT.PUSH);
		addOutputButton.setText(DocometreMessages.AddStimulusOutputButton);
		addOutputButton.setToolTipText(DocometreMessages.AddStimulusOutputButtonTooltip);
		addOutputButton.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				addOutput();
			}
		});
		
		outputsListViewer = new ListViewer(outputsContainer, SWT.BORDER | SWT.MULTI | SWT.V_SCROLL | SWT.H_SCROLL);
		outputsListViewer.getList().setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		outputsListViewer.setContentProvider(ArrayContentProvider.getInstance());
		outputsListViewer.setLabelProvider(new LabelProvider() {
			@Override
			public String getText(Object element) {
				StimulusSignal signal = (StimulusSignal) element;
				if(signal.error != null) return signal.name + " - " + signal.error;
				return signal.name;
			}
		});
		outputsListViewer.setInput(signals);
		createOutputsListContextMenu();
		updateOutputsCombo();
		
		// Chart
		Composite chartContainer = new Composite(sashForm, SWT.NONE);
		GridLayout chartLayout = new GridLayout(1, false);
		chartLayout.marginLeft = 0;
		chartContainer.setLayout(chartLayout);
		createChart(chartContainer);
		
		sashForm.setWeights(new int[] {20, 80});
		
		// All the outputs are displayed when the dialog is opened
		outputsListViewer.addSelectionChangedListener(event -> updateChart());
		outputsListViewer.addDoubleClickListener(event -> modifySelectedOutput());
		outputsListViewer.setSelection(new StructuredSelection(signals));
		updateChart();
		
		updateMessage();
		
		return container;
	}
	
	/*
	 * Default message, or files of the listed stimuli which can't be displayed
	 */
	private void updateMessage() {
		List<String> errors = new ArrayList<>();
		for (StimulusSignal signal : signals) {
			if(signal.error != null) errors.add(NLS.bind(DocometreMessages.StimulusEditorSignalError, new Object[] {signal.name, signal.error, signal.stimulus.getAbsolutePathToFile()}));
		}
		if(errors.isEmpty()) setMessage(DocometreMessages.StimulusEditorDialogMessage);
		else setMessage(String.join("\n", errors), IMessageProvider.WARNING);
	}
	
	/*
	 * The combo proposes the outputs declared as stimulus which are not yet in the list, the first one
	 * being selected. Disabled and empty if all of them are in the list.
	 */
	private void updateOutputsCombo() {
		Set<String> listedOutputs = new HashSet<>();
		for (StimulusSignal signal : signals) listedOutputs.add(signal.stimulus.getOutput());
		List<String> availableOutputs = new ArrayList<>();
		for (String output : outputsProposal) {
			if(!listedOutputs.contains(output)) availableOutputs.add(output);
		}
		outputsComboViewer.setInput(availableOutputs.toArray(new String[availableOutputs.size()]));
		if(!availableOutputs.isEmpty()) outputsComboViewer.setSelection(new StructuredSelection(availableOutputs.get(0)));
		outputsComboViewer.getCombo().setEnabled(!availableOutputs.isEmpty());
		updateAddOutputButton();
	}
	
	private void updateAddOutputButton() {
		if(addOutputButton == null || addOutputButton.isDisposed()) return;
		addOutputButton.setEnabled(outputsComboViewer.getCombo().isEnabled() && !outputsComboViewer.getStructuredSelection().isEmpty());
	}
	
	/*
	 * Adds the output selected in the combo to the list, without samples : it has no curve yet.
	 * It is added to the selected outputs.
	 */
	private void addOutput() {
		Object output = outputsComboViewer.getStructuredSelection().getFirstElement();
		if(output == null) return;
		StimulusSignal signal = createSignal(new Stimulus(output.toString(), ""), signals.size() + 1);
		signal.values = new float[0];
		signal.added = true;
		signals.add(signal);
		outputsListViewer.refresh();
		List<StimulusSignal> selectedSignals = getSelectedSignals();
		selectedSignals.add(signal);
		outputsListViewer.setSelection(new StructuredSelection(selectedSignals), true);
		updateOutputsCombo();
		updateChart();
	}
	
	/*
	 * Removes the selected outputs from the list : they can be added again with the combo
	 */
	private void removeSelectedOutputs() {
		List<StimulusSignal> selectedSignals = getSelectedSignals();
		if(selectedSignals.isEmpty()) return;
		if(selectedSignals.contains(modifiedSignal)) closeModifyDialog();
		signals.removeAll(selectedSignals);
		updateSaveButton();
		outputsListViewer.refresh();
		outputsListViewer.setSelection(StructuredSelection.EMPTY);
		updateOutputsCombo();
		updateChart();
		updateMessage();
	}
	
	/*
	 * Signals of the selected outputs
	 */
	private List<StimulusSignal> getSelectedSignals() {
		// toArray() rather than toList() : raw List in older JFace versions (type safety warnings)
		List<StimulusSignal> selectedSignals = new ArrayList<>();
		for (Object element : outputsListViewer.getStructuredSelection().toArray()) selectedSignals.add((StimulusSignal) element);
		return selectedSignals;
	}
	
	/*
	 * The signal of the selected output, if it is the only one
	 */
	private StimulusSignal getSingleSelectedSignal() {
		IStructuredSelection selection = outputsListViewer.getStructuredSelection();
		return selection.size() == 1 ? (StimulusSignal) selection.getFirstElement() : null;
	}
	
	private boolean isAnalog(StimulusSignal signal) {
		return StimulusFunction.isAnalogOutput(process, signal.stimulus.getOutput());
	}
	
	private boolean isDigital(StimulusSignal signal) {
		return StimulusFunction.isDigitalOutput(process, signal.stimulus.getOutput());
	}
	
	/* Analog or digital output : its signal can be modified */
	private boolean isModifiable(StimulusSignal signal) {
		return isAnalog(signal) || isDigital(signal);
	}
	
	/*
	 * Opens the dialog which modifies the signal of the selected output, if it is an analog or a digital 
	 * one. Each Apply of this dialog updates the signal and its curve. If this dialog is already opened, 
	 * it modifies now the signal of the selected output (opened again if the kind of output changes).
	 */
	private void modifySelectedOutput() {
		StimulusSignal signal = getSingleSelectedSignal();
		if(signal == null) return;
		if(!isModifiable(signal)) {
			MessageDialog.openInformation(getShell(), DocometreMessages.StimulusEditorDialogTitle, NLS.bind(DocometreMessages.StimulusOutputNotModifiable, signal.name));
			return;
		}
		boolean digital = isDigital(signal);
		if(isModifyDialogOpened() && modifyDialog.isDigital() != digital) closeModifyDialog();
		modifiedSignal = signal;
		if(isModifyDialogOpened()) {
			modifyDialog.setOutput(signal.name, signal.sampleFrequency);
			modifyDialog.getShell().setActive();
			return;
		}
		modifyDialog = new StimulusModifyDialog(getShell(), signal.name, digital, signal.sampleFrequency, signal.getDuration() * 1000, this::applyModification);
		modifyDialog.open();
	}
	
	private boolean isModifyDialogOpened() {
		return modifyDialog != null && modifyDialog.getShell() != null && !modifyDialog.getShell().isDisposed();
	}
	
	private void closeModifyDialog() {
		if(isModifyDialogOpened()) modifyDialog.close();
		modifyDialog = null;
		modifiedSignal = null;
	}
	
	/*
	 * Apply of the modify dialog : the modified signal is displayed (added to the selection if needed)
	 * with its new samples, the other curves and the zoom being kept
	 */
	private void applyModification(double from, double to, StimulusShapes.Shape shape, StimulusShapes.Combination combination) {
		StimulusSignal signal = modifiedSignal;
		if(signal == null || outputsListViewer.getList().isDisposed()) return;
		signal.values = StimulusShapes.apply(signal.values, signal.sampleFrequency, from, to, shape, combination);
		// File not read before : its samples are now those of the modifications
		signal.error = signal.isDisplayable() ? null : DocometreMessages.StimulusEditorNotEnoughSamples;
		signal.modified = true;
		updateSaveButton();
		outputsListViewer.update(signal, null);
		List<StimulusSignal> selectedSignals = getSelectedSignals();
		if(!selectedSignals.contains(signal)) {
			selectedSignals.add(signal);
			// The selection listener updates the chart
			outputsListViewer.setSelection(new StructuredSelection(selectedSignals), true);
		} else updateChart();
		updateMessage();
	}
	
	/*
	 * Context menu of the list : modification of the selected output (also with a double click) and 
	 * removal of the selected outputs (also with the Delete key)
	 */
	private void createOutputsListContextMenu() {
		org.eclipse.swt.widgets.List list = outputsListViewer.getList();
		Menu menu = new Menu(list);
		MenuItem modifyMenuItem = new MenuItem(menu, SWT.PUSH);
		modifyMenuItem.setText(DocometreMessages.ModifyStimulusOutputMenu);
		modifyMenuItem.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				modifySelectedOutput();
			}
		});
		new MenuItem(menu, SWT.SEPARATOR);
		MenuItem removeMenuItem = new MenuItem(menu, SWT.PUSH);
		removeMenuItem.setText(DocometreMessages.RemoveStimulusOutputsMenu);
		removeMenuItem.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				removeSelectedOutputs();
			}
		});
		menu.addMenuListener(new MenuAdapter() {
			@Override
			public void menuShown(MenuEvent e) {
				StimulusSignal signal = getSingleSelectedSignal();
				modifyMenuItem.setEnabled(signal != null && isModifiable(signal));
				removeMenuItem.setEnabled(!outputsListViewer.getStructuredSelection().isEmpty());
			}
		});
		list.setMenu(menu);
		list.addKeyListener(new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent e) {
				if(e.keyCode == SWT.DEL) removeSelectedOutputs();
			}
		});
	}
	
	private void createChart(Composite parent) {
		if(Activator.useOpenGLV2()) {
			glChart = GLChart1D.createChart(parent, 1, new Curve1DData[0]);
			glChart.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
			glChart.setXAxisLabel(DocometreMessages.XAxisLabelTime);
			glChart.setMarkersInteractive(false);
			glChart.setMarkersMenuItemsVisible(false);
			glChart.setRealTime(false); // signals loaded from files: scroll mode, no sweep mode nor pause
			glChart.addViewListener((view, automatic) -> glUserView = automatic ? null : view);
		} else {
			FontData fontData = parent.getFont().getFontData()[0];
			swtChart = new XYSWTChart(parent, SWT.DOUBLE_BUFFERED, fontData.getName(), fontData.getStyle(), fontData.getHeight());
			swtChart.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
			swtChart.setBackground(parent.getDisplay().getSystemColor(SWT.COLOR_BLACK));
			swtChart.setShowCursor(Activator.getDefault().getPreferenceStore().getBoolean(GeneralPreferenceConstants.SHOW_CURSOR));
			swtChart.setLegendPosition(SWT.BOTTOM);
		}
	}
	
	/*
	 * Displays the curves of the selected outputs
	 */
	private void updateChart() {
		List<StimulusSignal> selectedSignals = getSelectedSignals();
		List<StimulusSignal> displayedSignals = new ArrayList<>();
		// In the order of the list
		for (StimulusSignal signal : signals) {
			if(selectedSignals.contains(signal) && signal.isDisplayable()) displayedSignals.add(signal);
		}
		if(glChart != null && !glChart.isDisposed()) updateGLChart(displayedSignals);
		if(swtChart != null && !swtChart.isDisposed()) updateSWTChart(displayedSignals);
	}
	
	private void updateGLChart(List<StimulusSignal> selectedSignals) {
		double[] userView = glUserView;
		glChart.removeAllCurves();
		// The window is the longest duration : all the signals are displayed from t = 0. The curves are
		// created again : reducing the window of a curve would remove its first samples.
		double windowTimeWidth = 0;
		for (StimulusSignal signal : selectedSignals) windowTimeWidth = Math.max(windowTimeWidth, signal.getDuration());
		if(windowTimeWidth > 0) glChart.setWindowTimeWidth(windowTimeWidth);
		for (StimulusSignal signal : selectedSignals) {
			Curve1DData curve = new Curve1DData(signal.name, signal.sampleFrequency, signal.values);
			curve.setColor(signal.rgb.red, signal.rgb.green, signal.rgb.blue);
			glChart.addCurve(curve);
		}
		if(userView == null || selectedSignals.isEmpty()) {
			glChart.resetZoom();
			return;
		}
		// Zoom of the user kept : in scroll mode, the abscissas of the zoom window are relative to the last
		// sample of the curves (see GLDataEditor)
		double lastSampleTime = 0;
		for (Curve1DData curve : glChart.getCurves()) lastSampleTime = Math.max(lastSampleTime, curve.getLastSampleTime());
		try {
			glChart.setZoomWindow(userView[0] - lastSampleTime, userView[1] - lastSampleTime, userView[2], userView[3]);
			glUserView = userView;
		} catch (IllegalArgumentException e) {
			glChart.resetZoom();
		}
	}
	
	private void updateSWTChart(List<StimulusSignal> selectedSignals) {
		Window previousWindow = swtChart.getWindow();
		boolean zoomed = previousWindow != null && automaticSWTWindow != null && previousWindow != automaticSWTWindow;
		for (XYSWTSerie serie : swtChart.getSeries()) swtChart.removeSerie(serie.getTitle());
		for (StimulusSignal signal : selectedSignals) {
			double[] xValues = new double[signal.values.length];
			double[] yValues = new double[signal.values.length];
			for (int i = 0; i < yValues.length; i++) {
				xValues[i] = i / signal.sampleFrequency;
				yValues[i] = signal.values[i];
			}
			Color color = DocometreApplication.getColor(signal.rgb);
			swtChart.createSerie(xValues, yValues, signal.name, color, 1);
		}
		if(swtChart.getSeriesNumber() == 0) {
			automaticSWTWindow = new Window(0, 1, 0, 1);
			swtChart.setWindow(automaticSWTWindow);
		} else {
			swtChart.reset();
			// Constant signals : the window must not be empty
			Window window = swtChart.getWindow();
			double xMin = window.getXMin(), xMax = window.getXMax(), yMin = window.getYMin(), yMax = window.getYMax();
			if(!(xMax > xMin)) xMax = xMin + 1;
			if(!(yMax > yMin)) {
				double delta = Math.max(1, Math.abs(yMin));
				yMin = yMin - delta;
				yMax = yMax + delta;
			}
			automaticSWTWindow = new Window(xMin, xMax, yMin, yMax);
			// Zoom of the user kept
			swtChart.setWindow(zoomed ? previousWindow : automaticSWTWindow);
		}
		swtChart.redraw();
		swtChart.update();
	}
	
	@Override
	protected void createButtonsForButtonBar(Composite parent) {
		createButton(parent, SAVE_ID, DocometreMessages.StimulusEditorSaveButton, false);
		createButton(parent, IDialogConstants.CLOSE_ID, IDialogConstants.CLOSE_LABEL, true);
		updateSaveButton();
	}
	
	@Override
	protected void buttonPressed(int buttonId) {
		if(buttonId == SAVE_ID) save();
		else if(buttonId == IDialogConstants.CLOSE_ID) {
			if(canClose()) close();
		} else super.buttonPressed(buttonId);
	}
	
	/*
	 * Close box of the title bar and Escape key
	 */
	@Override
	protected void handleShellCloseEvent() {
		if(canClose()) super.handleShellCloseEvent();
	}
	
	private List<StimulusSignal> getModifiedSignals() {
		List<StimulusSignal> modifiedSignals = new ArrayList<>();
		for (StimulusSignal signal : signals) {
			if(signal.modified) modifiedSignals.add(signal);
		}
		return modifiedSignals;
	}
	
	private void updateSaveButton() {
		Button saveButton = getButton(SAVE_ID);
		if(saveButton != null && !saveButton.isDisposed()) saveButton.setEnabled(!getModifiedSignals().isEmpty());
	}
	
	/*
	 * The editor can be closed if there is no unsaved modified signal or if the user confirms
	 */
	private boolean canClose() {
		if(getModifiedSignals().isEmpty()) return true;
		return MessageDialog.openQuestion(getShell(), DocometreMessages.StimulusEditorCloseTitle, DocometreMessages.StimulusEditorCloseQuestion);
	}
	
	/*
	 * Error of the name of the folder where the signals are saved, null if it is valid : a valid name of
	 * folder at the root of the experiment, not used by a resource which is not a simple folder
	 */
	private static String getSaveFolderError(IProject experiment, String folderName) {
		IStatus status = ResourcesPlugin.getWorkspace().validateName(folderName, IResource.FOLDER);
		if(!status.isOK()) return status.getMessage();
		IResource member = experiment.findMember(folderName);
		if(member == null) return null;
		boolean isFolder = member.getType() == IResource.FOLDER && (ResourceType.isFolder(member) || ResourceType.getResourceType(member) == ResourceType.ANY);
		return isFolder ? null : NLS.bind(DocometreMessages.StimulusSaveFolderNotFolder, folderName);
	}
	
	/*
	 * Saves the modified signals in a folder of the experiment, after confirmation of its name
	 */
	private void save() {
		List<StimulusSignal> modifiedSignals = getModifiedSignals();
		if(modifiedSignals.isEmpty()) return;
		IProject experiment = StimulusPaths.getExperiment(process == null ? null : process.getResource());
		if(experiment == null || !experiment.exists()) {
			MessageDialog.openError(getShell(), DocometreMessages.StimulusSaveDialogTitle, DocometreMessages.StimulusSaveNoExperiment);
			return;
		}
		InputDialog inputDialog = new InputDialog(getShell(), DocometreMessages.StimulusSaveDialogTitle, NLS.bind(DocometreMessages.StimulusSaveDialogMessage, experiment.getName()), saveFolder, 
				value -> getSaveFolderError(experiment, value.trim()));
		if(inputDialog.open() != InputDialog.OK) return;
		saveFolder = inputDialog.getValue().trim();
		IFolder folder = experiment.getFolder(saveFolder);
		List<StimulusSignal> savedSignals = new ArrayList<>();
		try {
			ResourcesPlugin.getWorkspace().run(monitor -> {
				if(!folder.exists()) {
					folder.create(true, true, monitor);
					ResourceProperties.setTypePersistentProperty(folder, ResourceType.FOLDER.toString());
				} else if(ResourceType.getResourceType(folder) == ResourceType.ANY) ResourceProperties.setTypePersistentProperty(folder, ResourceType.FOLDER.toString());
				for (StimulusSignal signal : modifiedSignals) {
					IFile file = folder.getFile(signal.stimulus.getOutput() + ".samples");
					ByteArrayInputStream contents = new ByteArrayInputStream(toBytes(signal.values));
					if(file.exists()) file.setContents(contents, IResource.FORCE, monitor);
					else file.create(contents, IResource.FORCE, monitor);
					ResourceProperties.setTypePersistentProperty(file, ResourceType.SAMPLES.toString());
					signal.stimulus = new Stimulus(signal.stimulus.getOutput(), file.getLocation().toOSString());
					signal.modified = false;
					savedSignals.add(signal);
				}
			}, experiment, IResource.NONE, null);
		} catch (CoreException | RuntimeException e) {
			Activator.logErrorMessageWithCause(e);
			MessageDialog.openError(getShell(), DocometreMessages.StimulusSaveDialogTitle, NLS.bind(DocometreMessages.StimulusSaveError, saveFolder, e.getMessage()));
		}
		// Signals saved before an error are saved
		for (StimulusSignal signal : savedSignals) outputsListViewer.update(signal, null);
		updateSaveButton();
		updateMessage();
		// The experiments view is refreshed by the resources changes
	}
	
	/*
	 * Samples as in the .samples files : 32 bits floats, little endian
	 */
	private static byte[] toBytes(float[] values) {
		float[] samples = values == null ? new float[0] : values;
		ByteBuffer byteBuffer = ByteBuffer.allocate(samples.length * Float.BYTES).order(ByteOrder.LITTLE_ENDIAN);
		byteBuffer.asFloatBuffer().put(samples);
		return byteBuffer.array();
	}
	
	/**
	 * Stimuli of the block after the edition : the outputs of the list, in the same order, with their files
	 * (absolute paths, those of the saved signals for the saved ones). The outputs added in the editor 
	 * whose signal has not been saved have no file : they are not stimuli.
	 */
	public List<Stimulus> getStimuli() {
		List<Stimulus> stimuli = new ArrayList<>();
		for (StimulusSignal signal : signals) {
			if(signal.added && signal.stimulus.getAbsolutePathToFile().isEmpty()) continue;
			stimuli.add(signal.stimulus);
		}
		return stimuli;
	}
	
	@Override
	public boolean close() {
		closeModifyDialog();
		// OpenGL chart : its rendering is stopped and its resources released before its widgets are disposed
		if(glChart != null && !glChart.isDisposed()) glChart.close();
		glChart = null;
		return super.close();
	}
	
}
