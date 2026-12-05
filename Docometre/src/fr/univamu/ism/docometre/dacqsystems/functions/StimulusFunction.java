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

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IResourceVisitor;
import org.eclipse.core.resources.IWorkspaceRoot;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.Path;
import org.eclipse.jface.dialogs.IMessageProvider;
import org.eclipse.jface.dialogs.TitleAreaDialog;
import org.eclipse.jface.layout.TableColumnLayout;
import org.eclipse.jface.viewers.ArrayContentProvider;
import org.eclipse.jface.viewers.CellEditor;
import org.eclipse.jface.viewers.ColumnLabelProvider;
import org.eclipse.jface.viewers.ColumnViewerToolTipSupport;
import org.eclipse.jface.viewers.ColumnWeightData;
import org.eclipse.jface.viewers.ComboBoxViewerCellEditor;
import org.eclipse.jface.viewers.DialogCellEditor;
import org.eclipse.jface.viewers.EditingSupport;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.viewers.LabelProvider;
import org.eclipse.jface.viewers.TableViewer;
import org.eclipse.jface.viewers.TableViewerColumn;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Label;

import fr.univamu.ism.docometre.DocometreMessages;
import fr.univamu.ism.docometre.ObjectsController;
import fr.univamu.ism.docometre.ResourceType;
import fr.univamu.ism.docometre.dacqsystems.Channel;
import fr.univamu.ism.docometre.dacqsystems.ChannelProperties;
import fr.univamu.ism.docometre.dacqsystems.DACQConfiguration;
import fr.univamu.ism.docometre.dacqsystems.Process;
import fr.univamu.ism.docometre.dacqsystems.StimulusPaths;
import fr.univamu.ism.docometre.dacqsystems.adwin.ADWinAnOutModule;
import fr.univamu.ism.docometre.dacqsystems.adwin.ADWinDACQConfiguration;
import fr.univamu.ism.docometre.dacqsystems.adwin.ADWinDACQConfigurationProperties;
import fr.univamu.ism.docometre.dacqsystems.adwin.ADWinDigInOutModule;
import fr.univamu.ism.docometre.dacqsystems.adwin.ADWinProcess;
import fr.univamu.ism.docometre.dacqsystems.adwin.ADWinVariable;
import fr.univamu.ism.docometre.dacqsystems.adwin.ADWinVariableProperties;
import fr.univamu.ism.docometre.scripteditor.actions.FunctionFactory;
import fr.univamu.ism.process.Block;
import fr.univamu.ism.process.ScriptSegment;
import fr.univamu.ism.process.ScriptSegmentType;

/**
 * Generation, on one or several outputs (analog or digital outputs, variables) declared as stimulus
 * in the ADwin DACQ configuration, of the samples read in ".samples" files (32 bits floats).
 * 
 * The stimuli of the block are stored in its properties with indexed keys : stimuliNumberKey gives
 * their number N, outputKey_i and absolutePathToFileKey_i (0 <= i < N) the output and the file of each one.
 * A block saved before the management of several stimuli (only outputKey and absolutePathToFileKey,
 * without stimuliNumberKey) is read as a block with this single stimulus.
 * 
 * Paths of files inside the workspace are stored in a portable form (see StimulusPaths) : 
 * use getStimuli(Process) or getStimulusFile(Process, String) to get absolute paths.
 */
public class StimulusFunction extends GenericFunction {

	public static final String functionFileName = "STIMULUS.FUN";
	
	private static final long serialVersionUID = 1L;
	
	public static final String absolutePathToFileKey = "absolutePathToFile";
	public static final String outputKey = "output";
	public static final String frequencyRatioKey = "frequencyRatio";
	public static final String transferNumberKey = "transferNumber";
	public static final String stimuliNumberKey = "stimuliNumber";
	
	/**
	 * One stimulus of the block : the output on which the samples of the file are generated
	 */
	public static final class Stimulus {
		
		private String output;
		private String absolutePathToFile;
		
		public Stimulus(String output, String absolutePathToFile) {
			this.output = output == null ? "" : output;
			this.absolutePathToFile = absolutePathToFile == null ? "" : absolutePathToFile;
		}
		
		public String getOutput() {
			return output;
		}
		
		public String getAbsolutePathToFile() {
			return absolutePathToFile;
		}
		
	}
	
	private transient TitleAreaDialog titleAreaDialog;
	private transient Process guiProcess;
	private transient String[] guiProposal;
	private transient List<Stimulus> editedStimuli;
	private transient Button editButton;
	
	@Override
	public String getFunctionFileName() {
		return functionFileName;
	}
	
	public static String getOutputKey(int index) {
		return outputKey + "_" + index;
	}
	
	public static String getAbsolutePathToFileKey(int index) {
		return absolutePathToFileKey + "_" + index;
	}
	
	/**
	 * Stimuli stored in these properties of a stimulus block, in the old format (a single stimulus) or
	 * in the new one (indexed keys)
	 */
	public static List<Stimulus> getStimuli(Map<String, String> properties) {
		List<Stimulus> stimuli = new ArrayList<>();
		String stimuliNumber = properties.get(stimuliNumberKey);
		if(stimuliNumber != null) {
			int number = 0;
			try {
				number = Integer.parseInt(stimuliNumber.trim());
			} catch (NumberFormatException e) {
				number = 0;
			}
			for (int i = 0; i < number; i++) {
				stimuli.add(new Stimulus(properties.get(getOutputKey(i)), properties.get(getAbsolutePathToFileKey(i))));
			}
		} else {
			// Block saved before the management of several stimuli
			String output = properties.get(outputKey);
			String absolutePathToFile = properties.get(absolutePathToFileKey);
			boolean hasOutput = output != null && !output.isEmpty();
			boolean hasFile = absolutePathToFile != null && !absolutePathToFile.isEmpty();
			if(hasOutput || hasFile) stimuli.add(new Stimulus(output, absolutePathToFile));
		}
		return stimuli;
	}
	
	/**
	 * Stimuli of this block, as saved (files paths possibly in portable form, see StimulusPaths)
	 */
	public List<Stimulus> getStimuli() {
		return getStimuli(getProperties());
	}
	
	/**
	 * Stimuli of this block of this process, with absolute files paths
	 */
	public List<Stimulus> getStimuli(Process process) {
		IProject experiment = getExperiment(process);
		List<Stimulus> stimuli = new ArrayList<>();
		for (Stimulus stimulus : getStimuli()) {
			stimuli.add(new Stimulus(stimulus.getOutput(), StimulusPaths.resolve(stimulus.getAbsolutePathToFile(), experiment)));
		}
		return stimuli;
	}
	
	/**
	 * Absolute path of the file of the stimulus of this block of this process generated on this output, 
	 * null if this output is not a stimulus of this block
	 */
	public String getOutputStimulusFile(Process process, String output) {
		if(output == null) return null;
		for (Stimulus stimulus : getStimuli(process)) {
			if(output.equals(stimulus.getOutput())) return stimulus.getAbsolutePathToFile();
		}
		return null;
	}
	
	/**
	 * Experiment of this process, null if unknown
	 */
	private static IProject getExperiment(Process process) {
		return process == null ? null : StimulusPaths.getExperiment(process.getResource());
	}
	
	/**
	 * Stimulus blocks of the process, activated or not, in the order of its initialize, loop and finalize segments
	 */
	public static List<StimulusFunction> getStimulusFunctions(Process process) {
		List<StimulusFunction> stimulusFunctions = new ArrayList<>();
		ScriptSegment[] scriptSegments = new ScriptSegment[] {process.getInitializeBlocksContainer(), process.getLoopBlocksContainer(), process.getFinalizeBlocksContainer()};
		for (ScriptSegment scriptSegment : scriptSegments) {
			if(scriptSegment == null || scriptSegment.getBlocks() == null) continue;
			for (Block block : scriptSegment.getBlocks()) {
				if(block instanceof StimulusFunction) stimulusFunctions.add((StimulusFunction) block);
			}
		}
		return stimulusFunctions;
	}
	
	/**
	 * Absolute paths of the files of all the stimuli of the stimulus blocks of this process, activated or not
	 */
	public static Set<String> getStimuliFiles(Process process) {
		Set<String> files = new LinkedHashSet<>();
		for (StimulusFunction stimulusFunction : getStimulusFunctions(process)) {
			for (Stimulus stimulus : stimulusFunction.getStimuli(process)) {
				if(!stimulus.getAbsolutePathToFile().isEmpty()) files.add(stimulus.getAbsolutePathToFile());
			}
		}
		return files;
	}
	
	/**
	 * Stimulus files of this experiment used by the stimulus blocks (activated or not) of its processes.
	 * Process files are read from the disk : unsaved modifications are not taken into account.
	 */
	public static Set<IFile> getStimuliFiles(IProject experiment) throws CoreException {
		Set<IFile> stimuliFiles = new HashSet<>();
		if(experiment == null || !experiment.isAccessible()) return stimuliFiles;
		IWorkspaceRoot workspaceRoot = ResourcesPlugin.getWorkspace().getRoot();
		experiment.accept(new IResourceVisitor() {
			@Override
			public boolean visit(IResource resource) throws CoreException {
				if(resource.getType() != IResource.FILE || !ResourceType.isProcess(resource)) return true;
				Object object = ObjectsController.deserialize((IFile) resource);
				if(!(object instanceof Process)) return true;
				for (String file : getStimuliFiles((Process) object)) {
					IFile stimulusFile = workspaceRoot.getFileForLocation(new Path(file));
					if(stimulusFile != null && stimulusFile.exists() && experiment.equals(stimulusFile.getProject())) stimuliFiles.add(stimulusFile);
				}
				return true;
			}
		});
		return stimuliFiles;
	}
	
	/**
	 * Activated stimulus blocks of the process, in the order of its initialize, loop and finalize segments
	 */
	public static List<StimulusFunction> getActivatedStimulusFunctions(Process process) {
		List<StimulusFunction> stimulusFunctions = getStimulusFunctions(process);
		stimulusFunctions.removeIf(stimulusFunction -> !stimulusFunction.isActivated());
		return stimulusFunctions;
	}
	
	/**
	 * File of the stimulus generated on this output by the first activated stimulus block of the process
	 * which generates it, null if no activated stimulus block generates it
	 */
	public static String getStimulusFile(Process process, String output) {
		for (StimulusFunction stimulusFunction : getActivatedStimulusFunctions(process)) {
			String file = stimulusFunction.getOutputStimulusFile(process, output);
			if(file != null) return file;
		}
		return null;
	}
	
	/**
	 * Actual sample frequency (Hz) of the stimulus generated on this output : the global frequency of the
	 * DACQ configuration divided by an integer ratio, as in the generated ADbasic code (see getCode()).
	 * The global frequency if the output is not found, 1 if the global frequency is not valid.
	 */
	public static double getStimulusFrequency(Process process, String output) {
		DACQConfiguration dacqConfiguration = process == null ? null : process.getDACQConfiguration();
		if(dacqConfiguration == null) return 1;
		double globalFrequency = 0;
		try {
			globalFrequency = Double.parseDouble(dacqConfiguration.getProperty(ADWinDACQConfigurationProperties.GLOBAL_FREQUENCY));
		} catch (RuntimeException e) {
			globalFrequency = 0;
		}
		if(!(globalFrequency > 0)) return 1;
		for (Channel channel : dacqConfiguration.getChannels()) {
			if(!channel.getProperty(ChannelProperties.NAME).equals(output)) continue;
			try {
				double frequency = Double.parseDouble(channel.getProperty(ChannelProperties.SAMPLE_FREQUENCY));
				if(frequency > 0) return globalFrequency / Math.max(1, (int) (globalFrequency / frequency));
			} catch (RuntimeException e) {
				// Invalid sample frequency : global frequency
			}
		}
		return globalFrequency;
	}
	
	/**
	 * True if this output is an analog output : a channel of an analog outputs module or a float variable.
	 * False for a digital output (channel of a digital inputs/outputs module or int variable) or an output
	 * not declared in the DACQ configuration.
	 */
	public static boolean isAnalogOutput(Process process, String output) {
		Channel channel = getOutputChannel(process, output);
		if(channel == null) return false;
		if(channel instanceof ADWinVariable) return ADWinVariableProperties.FLOAT.equals(channel.getProperty(ADWinVariableProperties.TYPE));
		return channel.getModule() instanceof ADWinAnOutModule;
	}
	
	/**
	 * True if this output is a digital output (levels 0 and 1) : a channel of a digital inputs/outputs 
	 * module or an int variable. False for an analog output or an output not declared in the DACQ 
	 * configuration.
	 */
	public static boolean isDigitalOutput(Process process, String output) {
		Channel channel = getOutputChannel(process, output);
		if(channel == null) return false;
		if(channel instanceof ADWinVariable) return ADWinVariableProperties.INT.equals(channel.getProperty(ADWinVariableProperties.TYPE));
		return channel.getModule() instanceof ADWinDigInOutModule;
	}
	
	/*
	 * Channel of the DACQ configuration of the process whose name is this output, null if none
	 */
	private static Channel getOutputChannel(Process process, String output) {
		DACQConfiguration dacqConfiguration = process == null ? null : process.getDACQConfiguration();
		if(dacqConfiguration == null || output == null) return null;
		for (Channel channel : dacqConfiguration.getChannels()) {
			if(output.equals(channel.getProperty(ChannelProperties.NAME))) return channel;
		}
		return null;
	}
	
	/*
	 * The stimuli edited in the dialog are entirely written in the transient properties at each
	 * change : they are those saved when the dialog is validated (see ModifyFunctionalBlockCommand).
	 * Files paths inside the workspace are saved in their portable form.
	 */
	private void updateTransientProperties() {
		IProject experiment = getExperiment(guiProcess);
		getTransientProperties().put(stimuliNumberKey, String.valueOf(editedStimuli.size()));
		for (int i = 0; i < editedStimuli.size(); i++) {
			getTransientProperties().put(getOutputKey(i), editedStimuli.get(i).getOutput());
			String file = StimulusPaths.toPortable(editedStimuli.get(i).getAbsolutePathToFile(), experiment);
			getTransientProperties().put(getAbsolutePathToFileKey(i), file);
		}
	}
	
	@Override
	public Object getGUI(Object titleAreaDialog, Object parent, Object context) {
		if(!(context instanceof Process)) return null;
		
		this.titleAreaDialog = (TitleAreaDialog) titleAreaDialog;
		Process process = (Process) context;
		DACQConfiguration dacqConfiguration = process.getDACQConfiguration();
		String[] stimuliProposal = new String[0];
		if(dacqConfiguration instanceof ADWinDACQConfiguration) stimuliProposal = dacqConfiguration.getStimuliProposal();
		final String[] proposal = stimuliProposal;
		guiProcess = process;
		guiProposal = proposal;
		
		// Absolute paths in the dialog
		editedStimuli = getStimuli(process);
		// Stimuli of a previous cancelled edition must not be saved. Absolute paths inside the
		// workspace saved by a previous version are saved in their portable form.
		updateTransientProperties();
		
		Composite container  = (Composite) parent;
		Composite paramContainer = new Composite(container, SWT.NORMAL);
		paramContainer.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		paramContainer.setLayout(new GridLayout(3, false));
		
		Label stimuliLabel = new Label(paramContainer, SWT.NORMAL);
		stimuliLabel.setLayoutData(new GridData(SWT.RIGHT, SWT.TOP, false, false));
		stimuliLabel.setText(DocometreMessages.StimuliLabel);
		stimuliLabel.setToolTipText(DocometreMessages.PathToFileTooltip);
		
		Composite tableContainer = new Composite(paramContainer, SWT.NORMAL);
		GridData tableGridData = new GridData(SWT.FILL, SWT.FILL, true, true);
		tableGridData.widthHint = 600;
		tableGridData.heightHint = 150;
		tableContainer.setLayoutData(tableGridData);
		TableColumnLayout tableColumnLayout = new TableColumnLayout();
		tableContainer.setLayout(tableColumnLayout);
		
		TableViewer stimuliTableViewer = new TableViewer(tableContainer, SWT.BORDER | SWT.FULL_SELECTION | SWT.MULTI);
		stimuliTableViewer.getTable().setHeaderVisible(true);
		stimuliTableViewer.getTable().setLinesVisible(true);
		stimuliTableViewer.setContentProvider(ArrayContentProvider.getInstance());
		ColumnViewerToolTipSupport.enableFor(stimuliTableViewer);
		
		// Output column
		TableViewerColumn outputColumn = new TableViewerColumn(stimuliTableViewer, SWT.NONE);
		outputColumn.getColumn().setText(DocometreMessages.StimulusOutputColumn);
		tableColumnLayout.setColumnData(outputColumn.getColumn(), new ColumnWeightData(30, 120, true));
		outputColumn.setLabelProvider(new ColumnLabelProvider() {
			@Override
			public String getText(Object element) {
				return ((Stimulus)element).getOutput();
			}
		});
		outputColumn.setEditingSupport(new EditingSupport(stimuliTableViewer) {
			private ComboBoxViewerCellEditor cellEditor;
			@Override
			protected CellEditor getCellEditor(Object element) {
				if(cellEditor == null) {
					cellEditor = new ComboBoxViewerCellEditor(stimuliTableViewer.getTable(), SWT.READ_ONLY);
					cellEditor.setContentProvider(ArrayContentProvider.getInstance());
					cellEditor.setLabelProvider(new LabelProvider());
					cellEditor.setInput(proposal);
				}
				return cellEditor;
			}
			@Override
			protected boolean canEdit(Object element) {
				return true;
			}
			@Override
			protected Object getValue(Object element) {
				return ((Stimulus)element).getOutput();
			}
			@Override
			protected void setValue(Object element, Object value) {
				if(value == null) return;
				((Stimulus)element).output = value.toString();
				stimuliTableViewer.update(element, null);
				stimuliChanged();
			}
		});
		
		// File column
		TableViewerColumn fileColumn = new TableViewerColumn(stimuliTableViewer, SWT.NONE);
		fileColumn.getColumn().setText(DocometreMessages.StimulusFileColumn);
		tableColumnLayout.setColumnData(fileColumn.getColumn(), new ColumnWeightData(70, 200, true));
		fileColumn.setLabelProvider(new ColumnLabelProvider() {
			@Override
			public String getText(Object element) {
				return ((Stimulus)element).getAbsolutePathToFile();
			}
			@Override
			public String getToolTipText(Object element) {
				return ((Stimulus)element).getAbsolutePathToFile();
			}
		});
		fileColumn.setEditingSupport(new EditingSupport(stimuliTableViewer) {
			private DialogCellEditor cellEditor;
			@Override
			protected CellEditor getCellEditor(Object element) {
				if(cellEditor == null) {
					cellEditor = new DialogCellEditor(stimuliTableViewer.getTable()) {
						@Override
						protected Object openDialogBox(Control cellEditorWindow) {
							return openStimulusFileDialog(cellEditorWindow, (String) getValue());
						}
					};
				}
				return cellEditor;
			}
			@Override
			protected boolean canEdit(Object element) {
				return true;
			}
			@Override
			protected Object getValue(Object element) {
				return ((Stimulus)element).getAbsolutePathToFile();
			}
			@Override
			protected void setValue(Object element, Object value) {
				if(value == null) return;
				((Stimulus)element).absolutePathToFile = value.toString();
				stimuliTableViewer.update(element, null);
				stimuliChanged();
			}
		});
		
		stimuliTableViewer.setInput(editedStimuli);
		
		// Add and remove buttons
		Composite buttonsContainer = new Composite(paramContainer, SWT.NORMAL);
		buttonsContainer.setLayoutData(new GridData(SWT.FILL, SWT.TOP, false, false));
		GridLayout buttonsLayout = new GridLayout(1, true);
		buttonsLayout.marginWidth = 0;
		buttonsLayout.marginHeight = 0;
		buttonsContainer.setLayout(buttonsLayout);
		
		Button addButton = new Button(buttonsContainer, SWT.PUSH);
		addButton.setLayoutData(new GridData(SWT.FILL, SWT.TOP, true, false));
		addButton.setText(DocometreMessages.AddStimulusButton);
		addButton.setToolTipText(DocometreMessages.AddStimulusButtonTooltip);
		addButton.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				String file = openStimulusFileDialog(addButton, null);
				if(file == null) return;
				// First output declared as stimulus and not yet used by this block
				Set<String> usedOutputs = new HashSet<>();
				for (Stimulus stimulus : editedStimuli) usedOutputs.add(stimulus.getOutput());
				String output = "";
				for (String item : proposal) {
					if(!usedOutputs.contains(item)) {
						output = item;
						break;
					}
				}
				Stimulus stimulus = new Stimulus(output, file);
				editedStimuli.add(stimulus);
				stimuliTableViewer.refresh();
				stimuliTableViewer.reveal(stimulus);
				stimuliChanged();
				stimuliTableViewer.editElement(stimulus, 0);
			}
		});
		
		Button removeButton = new Button(buttonsContainer, SWT.PUSH);
		removeButton.setLayoutData(new GridData(SWT.FILL, SWT.TOP, true, false));
		removeButton.setText(DocometreMessages.RemoveStimulusButton);
		removeButton.setToolTipText(DocometreMessages.RemoveStimulusButtonTooltip);
		removeButton.setEnabled(false);
		removeButton.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				IStructuredSelection selection = stimuliTableViewer.getStructuredSelection();
				if(selection.isEmpty()) return;
				// toArray() rather than toList() : raw List in older JFace versions (type safety warnings)
				editedStimuli.removeAll(Arrays.asList(selection.toArray()));
				stimuliTableViewer.refresh();
				removeButton.setEnabled(false);
				stimuliChanged();
			}
		});
		stimuliTableViewer.addSelectionChangedListener(event -> removeButton.setEnabled(!event.getSelection().isEmpty()));
		
		editButton = new Button(buttonsContainer, SWT.PUSH);
		editButton.setLayoutData(new GridData(SWT.FILL, SWT.TOP, true, false));
		editButton.setText(DocometreMessages.EditStimuliButton);
		editButton.setToolTipText(DocometreMessages.EditStimuliButtonTooltip);
		updateEditButton();
		editButton.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				StimulusEditorDialog stimulusEditorDialog = new StimulusEditorDialog(editButton.getShell(), process, new ArrayList<>(editedStimuli), proposal);
				stimulusEditorDialog.open();
				// Outputs added or removed and files of the saved signals : saved when this dialog is validated
				List<Stimulus> stimuli = stimulusEditorDialog.getStimuli();
				if(!stimuli.equals(editedStimuli)) {
					editedStimuli.clear();
					editedStimuli.addAll(stimuli);
					stimuliTableViewer.refresh();
					stimuliChanged();
				}
			}
		});
		
		addCommentField(paramContainer, 2, context);
		
		validate();
		
		return paramContainer;
	}
	
	private void stimuliChanged() {
		updateTransientProperties();
		updateEditButton();
		validate();
	}
	
	/*
	 * The editor can be opened when the block has stimuli or when outputs are declared as stimulus in the
	 * DACQ configuration : signals can then be created in the editor without any samples file.
	 */
	private void updateEditButton() {
		if(editButton == null || editButton.isDisposed()) return;
		boolean hasDeclaredOutputs = guiProposal != null && guiProposal.length > 0;
		editButton.setEnabled(!editedStimuli.isEmpty() || hasDeclaredOutputs);
	}
	
	/*
	 * Error messages (validation not allowed) and warning messages of the dialog
	 */
	private void validate() {
		if(titleAreaDialog == null || guiProcess == null) return;
		
		String errorMessage = null;
		List<String> warningMessages = new ArrayList<>();
		
		if(editedStimuli.isEmpty()) errorMessage = DocometreMessages.NoStimulusDefined;
		
		Set<String> outputs = new HashSet<>();
		List<String> proposalList = Arrays.asList(guiProposal);
		for (int i = 0; i < editedStimuli.size() && errorMessage == null; i++) {
			Stimulus stimulus = editedStimuli.get(i);
			String output = stimulus.getOutput();
			String file = stimulus.getAbsolutePathToFile();
			if(output.isEmpty()) {
				errorMessage = NLS.bind(DocometreMessages.StimulusOutputEmpty, i + 1);
			} else if(!outputs.add(output)) {
				errorMessage = NLS.bind(DocometreMessages.StimulusOutputDuplicated, output);
			} else if(file.isEmpty()) {
				errorMessage = NLS.bind(DocometreMessages.StimulusFileEmpty, output);
			} else {
				if(!proposalList.contains(output)) warningMessages.add(NLS.bind(DocometreMessages.StimulusOutputNotDeclared, output));
				if(!(new File(file)).isFile()) warningMessages.add(NLS.bind(DocometreMessages.StimulusFileNotFound, file));
			}
		}
		
		if(errorMessage == null) {
			// Outputs already generated by another activated stimulus block of the process
			for (StimulusFunction stimulusFunction : getActivatedStimulusFunctions(guiProcess)) {
				if(stimulusFunction == this) continue;
				for (Stimulus stimulus : stimulusFunction.getStimuli()) {
					if(outputs.contains(stimulus.getOutput())) 
						warningMessages.add(NLS.bind(DocometreMessages.StimulusOutputUsedInAnotherBlock, stimulus.getOutput()));
				}
			}
		}
		
		titleAreaDialog.setErrorMessage(errorMessage);
		if(warningMessages.isEmpty()) {
			titleAreaDialog.setMessage(NLS.bind(DocometreMessages.FunctionConfigurationDialog_Message, getDescription(guiProcess)));
		} else {
			titleAreaDialog.setMessage(String.join("\n", new LinkedHashSet<>(warningMessages)), IMessageProvider.WARNING);
		}
	}
	
	/*
	 * Selection of a stimulus file, null if cancelled
	 */
	private String openStimulusFileDialog(Control control, String currentFile) {
		FileDialog fileDialog = new FileDialog(control.getShell(), SWT.OPEN);
		fileDialog.setText(DocometreMessages.StimulusFileDialogTitle);
		fileDialog.setFilterExtensions(new String[] {"*.samples", "*.*"});
		if(currentFile != null && !currentFile.isEmpty()) {
			File file = new File(currentFile);
			if(file.getParent() != null) fileDialog.setFilterPath(file.getParent());
			fileDialog.setFileName(file.getName());
		}
		return fileDialog.open();
	}
	
	@Override
	public String getCode(Object context, Object step, Object...objects) {
		if(!isActivated()) return GenericFunction.getCommentedCode(this, context);
		String code = "";
		Process process = (Process) context;
		
		if(process instanceof ADWinProcess) {
			if(step == ScriptSegmentType.INITIALIZE || step == ScriptSegmentType.LOOP || step == ScriptSegmentType.FINALIZE) {
				DACQConfiguration dacqConfiguration = process.getDACQConfiguration();
				float globalFrequency = Float.parseFloat(dacqConfiguration.getProperty(ADWinDACQConfigurationProperties.GLOBAL_FREQUENCY));
				Channel[] channels = dacqConfiguration.getChannels();
				String functionCode = FunctionFactory.getProperty(process, functionFileName, FUNCTION_CODE.toUpperCase());
				
				code = "\nREM Stimulus Function\n\n";
				for (Stimulus stimulus : getStimuli(process)) {
					String output = stimulus.getOutput();
					if(output.isEmpty()) continue;
					String transferNumber = "0";
					float frequency = globalFrequency;
					for (Channel channel : channels) {
						if(channel.getProperty(ChannelProperties.NAME).equals(output)) {
							frequency = Float.parseFloat(channel.getProperty(ChannelProperties.SAMPLE_FREQUENCY));
							transferNumber = channel.getProperty(ChannelProperties.TRANSFER_NUMBER);
						}
					}
					int frequencyRatio = (int)(globalFrequency / frequency);
					// The path to file is replaced last : it may contain any of the other keys
					String stimulusCode = functionCode.replaceAll(outputKey, Matcher.quoteReplacement(output));
					stimulusCode = stimulusCode.replaceAll(frequencyRatioKey, String.valueOf(frequencyRatio));
					stimulusCode = stimulusCode.replaceAll(transferNumberKey, Matcher.quoteReplacement(transferNumber));
					stimulusCode = stimulusCode.replace(absolutePathToFileKey, stimulus.getAbsolutePathToFile());
					code = code + stimulusCode + "\n\n";
				}
			}
		}
		return code;
	}
	
	@Override
	public Block clone() {
		StimulusFunction function = new StimulusFunction();
		super.clone(function);
		return function;
	}
	
}
