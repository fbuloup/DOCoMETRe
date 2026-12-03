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

import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.IMessageProvider;
import org.eclipse.jface.dialogs.TitleAreaDialog;
import org.eclipse.jface.viewers.ArrayContentProvider;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.viewers.LabelProvider;
import org.eclipse.jface.viewers.ListViewer;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.SashForm;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;

import fr.univamu.ism.docometre.Activator;
import fr.univamu.ism.docometre.DocometreApplication;
import fr.univamu.ism.docometre.DocometreMessages;
import fr.univamu.ism.docometre.chartxyz.Curve1DData;
import fr.univamu.ism.docometre.chartxyz.GLChart1D;
import fr.univamu.ism.docometre.dacqsystems.Process;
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
	private List<StimulusSignal> signals = new ArrayList<>();
	private ListViewer outputsListViewer;
	// One of these two charts, depending on the preferences
	private XYSWTChart swtChart;
	private GLChart1D glChart;

	/**
	 * @param stimuli stimuli of the block, with absolute files paths
	 */
	public StimulusEditorDialog(Shell parentShell, Process process, List<Stimulus> stimuli) {
		super(parentShell);
		this.process = process;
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
		Set<String> names = new HashSet<>();
		for (int i = 0; i < stimuli.size(); i++) {
			Stimulus stimulus = stimuli.get(i);
			StimulusSignal signal = new StimulusSignal();
			signal.stimulus = stimulus;
			// Unique names : names of the curves in the chart
			String name = stimulus.getOutput().isEmpty() ? NLS.bind(DocometreMessages.StimulusEditorUnknownOutput, i + 1) : stimulus.getOutput();
			if(!names.add(name)) {
				name = name + " (" + (i + 1) + ")";
				names.add(name);
			}
			signal.name = name;
			signal.rgb = DocometreApplication.getColor((byte) i).getRGB();
			signal.sampleFrequency = StimulusFunction.getStimulusFrequency(process, stimulus.getOutput());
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
		
		// Chart
		Composite chartContainer = new Composite(sashForm, SWT.NONE);
		GridLayout chartLayout = new GridLayout(1, false);
		chartLayout.marginLeft = 0;
		chartContainer.setLayout(chartLayout);
		createChart(chartContainer);
		
		sashForm.setWeights(new int[] {20, 80});
		
		// All the outputs are displayed when the dialog is opened
		outputsListViewer.addSelectionChangedListener(event -> updateChart());
		outputsListViewer.setSelection(new StructuredSelection(signals));
		updateChart();
		
		// Files which can't be displayed
		List<String> errors = new ArrayList<>();
		for (StimulusSignal signal : signals) {
			if(signal.error != null) errors.add(NLS.bind(DocometreMessages.StimulusEditorSignalError, new Object[] {signal.name, signal.error, signal.stimulus.getAbsolutePathToFile()}));
		}
		if(!errors.isEmpty()) setMessage(String.join("\n", errors), IMessageProvider.WARNING);
		
		return container;
	}
	
	private void createChart(Composite parent) {
		if(Activator.useOpenGLV2()) {
			glChart = GLChart1D.createChart(parent, 1, new Curve1DData[0]);
			glChart.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
			glChart.setXAxisLabel(DocometreMessages.XAxisLabelTime);
			glChart.setMarkersInteractive(false);
			glChart.setMarkersMenuItemsVisible(false);
			glChart.setRealTime(false); // signals loaded from files: scroll mode, no sweep mode nor pause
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
		List<StimulusSignal> selectedSignals = new ArrayList<>();
		IStructuredSelection selection = outputsListViewer.getStructuredSelection();
		// In the order of the list
		for (StimulusSignal signal : signals) {
			if(selection.toList().contains(signal) && signal.isDisplayable()) selectedSignals.add(signal);
		}
		if(glChart != null && !glChart.isDisposed()) updateGLChart(selectedSignals);
		if(swtChart != null && !swtChart.isDisposed()) updateSWTChart(selectedSignals);
	}
	
	private void updateGLChart(List<StimulusSignal> selectedSignals) {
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
		glChart.resetZoom();
	}
	
	private void updateSWTChart(List<StimulusSignal> selectedSignals) {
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
		if(swtChart.getSeriesNumber() == 0) swtChart.setWindow(new Window(0, 1, 0, 1));
		else {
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
			swtChart.setWindow(new Window(xMin, xMax, yMin, yMax));
		}
		swtChart.redraw();
		swtChart.update();
	}
	
	@Override
	protected void createButtonsForButtonBar(Composite parent) {
		createButton(parent, IDialogConstants.CLOSE_ID, IDialogConstants.CLOSE_LABEL, true);
	}
	
	@Override
	protected void buttonPressed(int buttonId) {
		if(buttonId == IDialogConstants.CLOSE_ID) close();
		else super.buttonPressed(buttonId);
	}
	
	@Override
	public boolean close() {
		// OpenGL chart : its rendering is stopped and its resources released before its widgets are disposed
		if(glChart != null && !glChart.isDisposed()) glChart.close();
		glChart = null;
		return super.close();
	}
	
}
