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

import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.resource.JFaceResources;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CLabel;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.custom.CTabItem;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

import fr.univamu.ism.docometre.DocometreMessages;
import fr.univamu.ism.docometre.dacqsystems.functions.StimulusShapes.Shape;

/**
 * Dialog of the stimulus editor (see StimulusEditorDialog) which applies a shape to the signal of an 
 * analog output : constant, ramp or sine between From and To (see StimulusShapes). 
 * 
 * The Apply button modifies the signal through the listener and the dialog stays open : several shapes
 * can be applied one after the other. The dialog is closed with the close box of its title bar or with
 * the Escape key.
 * 
 * The dialog is modeless : the stimulus editor (its parent) stays usable while it is open (selection of 
 * the displayed outputs, zoom of the chart...). The editor gives it another output to modify with
 * setOutput() : the values typed in the dialog are kept.
 * 
 * The tabs are a CTabFolder, styled by the theme (dark theme included), not a native TabFolder.
 */
public class StimulusModifyDialog extends Dialog {
	
	/**
	 * Called by the Apply button with valid values
	 */
	@FunctionalInterface
	public interface ApplyListener {
		void apply(double from, double to, Shape shape, boolean add);
	}
	
	/*
	 * Field of a tab : its text and its name in the error messages
	 */
	private static final class Field {
		private Text text;
		private String name;
	}
	
	private static final int APPLY_ID = IDialogConstants.CLIENT_ID + 1;
	
	private String output;
	private double sampleFrequency;
	// Duration (ms) of the signal when the dialog is opened : default value of To
	private double duration;
	private ApplyListener applyListener;
	
	private CTabFolder tabFolder;
	private CTabItem constantTabItem;
	private CTabItem rampTabItem;
	private CTabItem sineTabItem;
	private Field constantFrom, constantTo, constantAmplitude;
	private Field rampFrom, rampFirstAmplitude, rampTo, rampSecondAmplitude;
	private Field sineFrom, sineTo, sineAmplitude, sineFrequency, sinePhase, sineConstant;
	private Button addButton;
	private CLabel errorLabel;
	
	/**
	 * @param output name of the output of the modified signal
	 * @param sampleFrequency sample frequency of the signal (Hz)
	 * @param duration duration of the signal (ms)
	 */
	public StimulusModifyDialog(Shell parentShell, String output, double sampleFrequency, double duration, ApplyListener applyListener) {
		super(parentShell);
		this.output = output;
		this.sampleFrequency = sampleFrequency;
		this.duration = duration;
		this.applyListener = applyListener;
		setShellStyle((getShellStyle() & ~(SWT.APPLICATION_MODAL | SWT.PRIMARY_MODAL | SWT.SYSTEM_MODAL)) | SWT.MODELESS);
		setBlockOnOpen(false);
	}
	
	/**
	 * Output modified by the next Apply
	 * @param output name of the output of the modified signal
	 * @param sampleFrequency sample frequency of the signal (Hz)
	 */
	public void setOutput(String output, double sampleFrequency) {
		this.output = output;
		this.sampleFrequency = sampleFrequency;
		if(getShell() == null || getShell().isDisposed()) return;
		getShell().setText(NLS.bind(DocometreMessages.StimulusModifyDialogTitle, output));
		validate();
	}
	
	/*
	 * On the right of the stimulus editor if there is enough room on its monitor, otherwise in the 
	 * bottom right corner of the editor : the chart stays visible as far as possible
	 */
	@Override
	protected Point getInitialLocation(Point initialSize) {
		Shell parentShell = getParentShell();
		if(parentShell == null || parentShell.isDisposed()) return super.getInitialLocation(initialSize);
		Rectangle parentBounds = parentShell.getBounds();
		Rectangle monitorArea = parentShell.getMonitor().getClientArea();
		int x = parentBounds.x + parentBounds.width;
		int y = parentBounds.y + parentBounds.height - initialSize.y;
		if(x + initialSize.x > monitorArea.x + monitorArea.width) x = parentBounds.x + parentBounds.width - initialSize.x;
		x = Math.max(monitorArea.x, Math.min(x, monitorArea.x + monitorArea.width - initialSize.x));
		y = Math.max(monitorArea.y, Math.min(y, monitorArea.y + monitorArea.height - initialSize.y));
		return new Point(x, y);
	}
	
	@Override
	protected void configureShell(Shell newShell) {
		super.configureShell(newShell);
		newShell.setText(NLS.bind(DocometreMessages.StimulusModifyDialogTitle, output));
	}
	
	@Override
	protected Control createDialogArea(Composite parent) {
		Composite container = (Composite) super.createDialogArea(parent);
		
		String to = format(duration > 0 ? duration : 1000);
		
		tabFolder = new CTabFolder(container, SWT.TOP | SWT.BORDER);
		tabFolder.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		
		// Constant
		Composite constantComposite = createTab(DocometreMessages.StimulusConstantTab);
		constantTabItem = tabFolder.getItem(tabFolder.getItemCount() - 1);
		constantFrom = createField(constantComposite, DocometreMessages.StimulusFromLabel, "0");
		constantTo = createField(constantComposite, DocometreMessages.StimulusToLabel, to);
		constantAmplitude = createField(constantComposite, DocometreMessages.StimulusAmplitudeLabel, "0");
		
		// Ramp
		Composite rampComposite = createTab(DocometreMessages.StimulusRampTab);
		rampTabItem = tabFolder.getItem(tabFolder.getItemCount() - 1);
		createPointLabel(rampComposite, DocometreMessages.StimulusFirstPointLabel);
		rampFrom = createField(rampComposite, DocometreMessages.StimulusFromLabel, "0");
		rampFirstAmplitude = createField(rampComposite, DocometreMessages.StimulusAmplitudeLabel, "0");
		createPointLabel(rampComposite, DocometreMessages.StimulusSecondPointLabel);
		rampTo = createField(rampComposite, DocometreMessages.StimulusToLabel, to);
		rampSecondAmplitude = createField(rampComposite, DocometreMessages.StimulusAmplitudeLabel, "1");
		
		// Sine
		Composite sineComposite = createTab(DocometreMessages.StimulusSineTab);
		sineTabItem = tabFolder.getItem(tabFolder.getItemCount() - 1);
		sineFrom = createField(sineComposite, DocometreMessages.StimulusFromLabel, "0");
		sineTo = createField(sineComposite, DocometreMessages.StimulusToLabel, to);
		sineAmplitude = createField(sineComposite, DocometreMessages.StimulusAmplitudeLabel, "1");
		sineFrequency = createField(sineComposite, DocometreMessages.StimulusFrequencyLabel, "1");
		sinePhase = createField(sineComposite, DocometreMessages.StimulusPhaseLabel, "0");
		sineConstant = createField(sineComposite, DocometreMessages.StimulusConstantLabel, "0");
		
		tabFolder.setSelection(0);
		tabFolder.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				validate();
			}
		});
		
		addButton = new Button(container, SWT.CHECK);
		addButton.setText(DocometreMessages.StimulusAddToValuesButton);
		
		errorLabel = new CLabel(container, SWT.NONE);
		errorLabel.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		
		return container;
	}
	
	@Override
	protected void createButtonsForButtonBar(Composite parent) {
		createButton(parent, APPLY_ID, DocometreMessages.StimulusApplyButton, true);
		validate();
	}
	
	@Override
	protected Point getInitialSize() {
		Point size = super.getInitialSize();
		return new Point(Math.max(size.x, 400), size.y);
	}
	
	private Composite createTab(String title) {
		CTabItem tabItem = new CTabItem(tabFolder, SWT.NONE);
		tabItem.setText(title);
		Composite composite = new Composite(tabFolder, SWT.NONE);
		composite.setLayout(new GridLayout(2, false));
		tabItem.setControl(composite);
		return composite;
	}
	
	/*
	 * Bold and underlined title of a point of the ramp
	 */
	private void createPointLabel(Composite parent, String title) {
		Label label = new Label(parent, SWT.NONE);
		label.setText(title);
		label.setFont(JFaceResources.getFontRegistry().getBold(JFaceResources.DIALOG_FONT));
		label.setLayoutData(new GridData(SWT.LEFT, SWT.CENTER, false, false, 2, 1));
		label.addPaintListener(event -> {
			Point extent = event.gc.textExtent(label.getText());
			int y = label.getSize().y - 1;
			event.gc.setForeground(label.getForeground());
			event.gc.drawLine(0, y, Math.min(extent.x, label.getSize().x), y);
		});
	}
	
	private Field createField(Composite parent, String title, String value) {
		Label label = new Label(parent, SWT.NONE);
		label.setText(title);
		label.setLayoutData(new GridData(SWT.LEFT, SWT.CENTER, false, false));
		Field field = new Field();
		field.name = title.replaceAll("\\s*:\\s*$", "");
		field.text = new Text(parent, SWT.BORDER);
		field.text.setText(value);
		GridData gridData = new GridData(SWT.FILL, SWT.CENTER, true, false);
		gridData.widthHint = 120;
		field.text.setLayoutData(gridData);
		field.text.addModifyListener(event -> validate());
		return field;
	}
	
	private static String format(double value) {
		if(value == Math.rint(value) && Math.abs(value) < 1e15) return String.valueOf((long) value);
		return String.valueOf(value);
	}
	
	/*
	 * Value of a field : decimal point or comma, null if not a finite number
	 */
	private static Double getValue(Field field) {
		try {
			double value = Double.parseDouble(field.text.getText().trim().replace(',', '.'));
			return Double.isFinite(value) ? value : null;
		} catch (NumberFormatException e) {
			return null;
		}
	}
	
	private Field[] getSelectedFields() {
		CTabItem tabItem = tabFolder.getSelection() != null ? tabFolder.getSelection() : constantTabItem;
		if(tabItem == rampTabItem) return new Field[] {rampFrom, rampFirstAmplitude, rampTo, rampSecondAmplitude};
		if(tabItem == sineTabItem) return new Field[] {sineFrom, sineTo, sineAmplitude, sineFrequency, sinePhase, sineConstant};
		return new Field[] {constantFrom, constantTo, constantAmplitude};
	}
	
	private Field getFromField(Field[] fields) {
		return fields[0];
	}
	
	private Field getToField(Field[] fields) {
		return fields[0] == rampFrom ? rampTo : fields[1];
	}
	
	/*
	 * Error message of the values of the selected tab, null if they are valid
	 */
	private String getError() {
		Field[] fields = getSelectedFields();
		for (Field field : fields) {
			if(getValue(field) == null) return NLS.bind(DocometreMessages.StimulusValueNotNumber, field.name);
		}
		Field fromField = getFromField(fields);
		Field toField = getToField(fields);
		double from = getValue(fromField);
		double to = getValue(toField);
		if(from < 0) return NLS.bind(DocometreMessages.StimulusValueNegative, fromField.name);
		if(to <= from) return NLS.bind(DocometreMessages.StimulusValueNotGreater, toField.name, fromField.name);
		if(fields[0] == sineFrom && getValue(sineFrequency) <= 0) return NLS.bind(DocometreMessages.StimulusValueNotGreater, sineFrequency.name, "0");
		long fromIndex = StimulusShapes.getIndex(from, sampleFrequency);
		long toIndex = StimulusShapes.getIndex(to, sampleFrequency);
		if(toIndex <= fromIndex) return NLS.bind(DocometreMessages.StimulusNoSampleInInterval, new Object[] {format(from), format(to), format(sampleFrequency)});
		if(toIndex > StimulusShapes.MAXIMUM_SAMPLES_NUMBER) return NLS.bind(DocometreMessages.StimulusTooManySamples, String.valueOf(StimulusShapes.MAXIMUM_SAMPLES_NUMBER));
		return null;
	}
	
	private void validate() {
		if(errorLabel == null || errorLabel.isDisposed()) return;
		String error = getError();
		errorLabel.setText(error == null ? "" : error);
		errorLabel.setImage(error == null ? null : JFaceResources.getImage(Dialog.DLG_IMG_MESSAGE_ERROR));
		errorLabel.getParent().layout(new Control[] {errorLabel});
		Button applyButton = getButton(APPLY_ID);
		if(applyButton != null) applyButton.setEnabled(error == null);
	}
	
	private Shape getShape() {
		Field[] fields = getSelectedFields();
		if(fields[0] == rampFrom) return StimulusShapes.ramp(getValue(rampFirstAmplitude), getValue(rampSecondAmplitude));
		if(fields[0] == sineFrom) return StimulusShapes.sine(getValue(sineAmplitude), getValue(sineFrequency), getValue(sinePhase), getValue(sineConstant));
		return StimulusShapes.constant(getValue(constantAmplitude));
	}
	
	@Override
	protected void buttonPressed(int buttonId) {
		if(buttonId == APPLY_ID) {
			if(getError() != null) return;
			Field[] fields = getSelectedFields();
			applyListener.apply(getValue(getFromField(fields)), getValue(getToField(fields)), getShape(), addButton.getSelection());
		} else super.buttonPressed(buttonId);
	}

}
