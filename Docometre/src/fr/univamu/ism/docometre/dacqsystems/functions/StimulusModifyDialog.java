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

import java.util.ArrayList;
import java.util.List;

import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.resource.JFaceResources;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.custom.CTabItem;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

import fr.univamu.ism.docometre.DocometreMessages;
import fr.univamu.ism.docometre.dacqsystems.functions.StimulusShapes.Combination;
import fr.univamu.ism.docometre.dacqsystems.functions.StimulusShapes.Shape;

/**
 * Dialog of the stimulus editor (see StimulusEditorDialog) which applies a shape to the signal of an 
 * output between From and To (see StimulusShapes) :
 * - analog output : constant, ramp or sine. "Add to existing values" adds the values of the shape to
 *   the samples ;
 * - digital output (levels 0 and 1) : level or square signal. "Add to existing values" is a logical OR
 *   with the samples.
 * 
 * The Apply button modifies the signal through the listener and the dialog stays open : several shapes
 * can be applied one after the other. The dialog is closed with the close box of its title bar or with
 * the Escape key.
 * 
 * The dialog is modeless : the stimulus editor (its parent) stays usable while it is open (selection of 
 * the displayed outputs, zoom of the chart...). The editor gives it another output of the same kind 
 * (analog or digital) to modify with setOutput() : the values typed in the dialog are kept.
 * 
 * The tabs are a CTabFolder, styled by the theme (dark theme included), not a native TabFolder.
 */
public class StimulusModifyDialog extends Dialog {
	
	/**
	 * Called by the Apply button with valid values
	 */
	@FunctionalInterface
	public interface ApplyListener {
		void apply(double from, double to, Shape shape, Combination combination);
	}
	
	/*
	 * Field of a tab (text or read only combo) and its name in the error messages
	 */
	private static final class Field {
		private Text text;
		private Combo combo;
		private String name;
		
		/* Value : decimal point or comma, null if not a finite number */
		private Double getValue() {
			String value = text != null ? text.getText() : combo.getText();
			try {
				double doubleValue = Double.parseDouble(value.trim().replace(',', '.'));
				return Double.isFinite(doubleValue) ? doubleValue : null;
			} catch (NumberFormatException e) {
				return null;
			}
		}
	}
	
	/*
	 * Tab of a shape : its fields, the From and To ones being always present
	 */
	private abstract static class ShapeTab {
		// Not private : used by the anonymous subclasses
		CTabItem tabItem;
		List<Field> fields = new ArrayList<>();
		Field from;
		Field to;
		
		/* Error of the values specific to the shape, null if they are valid. Values are numbers. */
		String getError() {
			return null;
		}
		
		/* Shape of the values of the tab, which are valid */
		abstract Shape getShape();
	}
	
	private static final int APPLY_ID = IDialogConstants.CLIENT_ID + 1;
	private static final String[] DIGITAL_LEVELS = new String[] {"0", "1"};
	
	private String output;
	private double sampleFrequency;
	private boolean digital;
	// Duration (ms) of the signal when the dialog is opened : default value of To
	private double duration;
	private ApplyListener applyListener;
	
	private CTabFolder tabFolder;
	private List<ShapeTab> shapeTabs = new ArrayList<>();
	private Button addButton;
	// Error of the values : icon and text on two lines (wrapped)
	private Label errorImageLabel;
	private Label errorLabel;
	
	/**
	 * @param output name of the output of the modified signal
	 * @param digital true for a digital output (levels 0 and 1), false for an analog one
	 * @param sampleFrequency sample frequency of the signal (Hz)
	 * @param duration duration of the signal (ms)
	 */
	public StimulusModifyDialog(Shell parentShell, String output, boolean digital, double sampleFrequency, double duration, ApplyListener applyListener) {
		super(parentShell);
		this.output = output;
		this.digital = digital;
		this.sampleFrequency = sampleFrequency;
		this.duration = duration;
		this.applyListener = applyListener;
		setShellStyle((getShellStyle() & ~(SWT.APPLICATION_MODAL | SWT.PRIMARY_MODAL | SWT.SYSTEM_MODAL)) | SWT.MODELESS);
		setBlockOnOpen(false);
	}
	
	/**
	 * True for a digital output, false for an analog one : the tabs are not the same
	 */
	public boolean isDigital() {
		return digital;
	}
	
	/**
	 * Output modified by the next Apply, of the same kind (analog or digital) as the previous one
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
		
		tabFolder = new CTabFolder(container, SWT.TOP | SWT.BORDER);
		tabFolder.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		String to = format(duration > 0 ? duration : 1000);
		if(digital) {
			createLevelTab(to);
			createSquareTab(to);
		} else {
			createConstantTab(to);
			createRampTab(to);
			createSineTab(to);
		}
		tabFolder.setSelection(0);
		tabFolder.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				validate();
			}
		});
		
		addButton = new Button(container, SWT.CHECK);
		addButton.setText(DocometreMessages.StimulusAddToValuesButton);
		
		Composite errorContainer = new Composite(container, SWT.NONE);
		errorContainer.setLayoutData(new GridData(SWT.FILL, SWT.TOP, true, false));
		GridLayout errorLayout = new GridLayout(2, false);
		errorLayout.marginWidth = 0;
		errorLayout.marginHeight = 0;
		errorContainer.setLayout(errorLayout);
		errorImageLabel = new Label(errorContainer, SWT.NONE);
		errorImageLabel.setLayoutData(new GridData(SWT.LEFT, SWT.TOP, false, false));
		errorLabel = new Label(errorContainer, SWT.WRAP);
		GridData errorLayoutData = new GridData(SWT.FILL, SWT.TOP, true, false);
		// Width of the dialog, two lines : the size of the dialog does not change with the message
		errorLayoutData.widthHint = 1;
		errorLayoutData.heightHint = 2 * errorLabel.computeSize(SWT.DEFAULT, SWT.DEFAULT).y;
		errorLabel.setLayoutData(errorLayoutData);
		
		return container;
	}
	
	/*
	 * Analog : v = Amplitude
	 */
	private void createConstantTab(String to) {
		ShapeTab shapeTab = new ShapeTab() {
			@Override
			Shape getShape() {
				return StimulusShapes.constant(fields.get(2).getValue());
			}
		};
		Composite composite = createTab(shapeTab, DocometreMessages.StimulusConstantTab);
		shapeTab.from = createTextField(shapeTab, composite, DocometreMessages.StimulusFromLabel, "0");
		shapeTab.to = createTextField(shapeTab, composite, DocometreMessages.StimulusToLabel, to);
		createTextField(shapeTab, composite, DocometreMessages.StimulusAmplitudeLabel, "0");
	}
	
	/*
	 * Analog : linear from the first point (From, Amplitude) to the second one (To, Amplitude)
	 */
	private void createRampTab(String to) {
		ShapeTab shapeTab = new ShapeTab() {
			@Override
			Shape getShape() {
				return StimulusShapes.ramp(fields.get(1).getValue(), fields.get(3).getValue());
			}
		};
		Composite composite = createTab(shapeTab, DocometreMessages.StimulusRampTab);
		createPointLabel(composite, DocometreMessages.StimulusFirstPointLabel);
		shapeTab.from = createTextField(shapeTab, composite, DocometreMessages.StimulusFromLabel, "0");
		createTextField(shapeTab, composite, DocometreMessages.StimulusAmplitudeLabel, "0");
		createPointLabel(composite, DocometreMessages.StimulusSecondPointLabel);
		shapeTab.to = createTextField(shapeTab, composite, DocometreMessages.StimulusToLabel, to);
		createTextField(shapeTab, composite, DocometreMessages.StimulusAmplitudeLabel, "1");
	}
	
	/*
	 * Analog : v = Constant + Amplitude * sin(2 * PI * Frequency * t + Phase)
	 */
	private void createSineTab(String to) {
		ShapeTab shapeTab = new ShapeTab() {
			@Override
			String getError() {
				Field frequency = fields.get(3);
				if(frequency.getValue() <= 0) return NLS.bind(DocometreMessages.StimulusValueNotGreater, frequency.name, "0");
				return null;
			}
			@Override
			Shape getShape() {
				return StimulusShapes.sine(fields.get(2).getValue(), fields.get(3).getValue(), fields.get(4).getValue(), fields.get(5).getValue());
			}
		};
		Composite composite = createTab(shapeTab, DocometreMessages.StimulusSineTab);
		shapeTab.from = createTextField(shapeTab, composite, DocometreMessages.StimulusFromLabel, "0");
		shapeTab.to = createTextField(shapeTab, composite, DocometreMessages.StimulusToLabel, to);
		createTextField(shapeTab, composite, DocometreMessages.StimulusAmplitudeLabel, "1");
		createTextField(shapeTab, composite, DocometreMessages.StimulusFrequencyLabel, "1");
		createTextField(shapeTab, composite, DocometreMessages.StimulusPhaseLabel, "0");
		createTextField(shapeTab, composite, DocometreMessages.StimulusConstantLabel, "0");
	}
	
	/*
	 * Digital : level 0 or 1
	 */
	private void createLevelTab(String to) {
		ShapeTab shapeTab = new ShapeTab() {
			@Override
			Shape getShape() {
				return StimulusShapes.constant(fields.get(2).getValue());
			}
		};
		Composite composite = createTab(shapeTab, DocometreMessages.StimulusLevelTab);
		shapeTab.from = createTextField(shapeTab, composite, DocometreMessages.StimulusFromLabel, "0");
		shapeTab.to = createTextField(shapeTab, composite, DocometreMessages.StimulusToLabel, to);
		createComboField(shapeTab, composite, DocometreMessages.StimulusAmplitudeLabel, "0");
	}
	
	/*
	 * Digital : square signal, Initial state during Initial state time in each period, the opposite
	 * state during the rest of the period. The frequency is limited to the half of the sample frequency
	 * (at least two samples per period).
	 */
	private void createSquareTab(String to) {
		ShapeTab shapeTab = new ShapeTab() {
			@Override
			String getError() {
				Field frequency = fields.get(2);
				Field initialStateTime = fields.get(4);
				if(frequency.getValue() <= 0) return NLS.bind(DocometreMessages.StimulusValueNotGreater, frequency.name, "0");
				if(frequency.getValue() > sampleFrequency / 2) return NLS.bind(DocometreMessages.StimulusValueTooHigh, frequency.name, format(sampleFrequency / 2));
				double period = 1000 / frequency.getValue();
				if(initialStateTime.getValue() <= 0 || initialStateTime.getValue() >= period) return NLS.bind(DocometreMessages.StimulusValueNotInPeriod, initialStateTime.name, format(period));
				return null;
			}
			@Override
			Shape getShape() {
				return StimulusShapes.square(fields.get(2).getValue(), fields.get(3).getValue().intValue(), fields.get(4).getValue() / 1000);
			}
		};
		Composite composite = createTab(shapeTab, DocometreMessages.StimulusSquareTab);
		shapeTab.from = createTextField(shapeTab, composite, DocometreMessages.StimulusFromLabel, "0");
		shapeTab.to = createTextField(shapeTab, composite, DocometreMessages.StimulusToLabel, to);
		createTextField(shapeTab, composite, DocometreMessages.StimulusFrequencyLabel, "1");
		createComboField(shapeTab, composite, DocometreMessages.StimulusInitialStateLabel, "0");
		createTextField(shapeTab, composite, DocometreMessages.StimulusInitialStateTimeLabel, "500");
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
	
	private Composite createTab(ShapeTab shapeTab, String title) {
		shapeTab.tabItem = new CTabItem(tabFolder, SWT.NONE);
		shapeTab.tabItem.setText(title);
		Composite composite = new Composite(tabFolder, SWT.NONE);
		composite.setLayout(new GridLayout(2, false));
		shapeTab.tabItem.setControl(composite);
		shapeTabs.add(shapeTab);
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
	
	private Field createField(ShapeTab shapeTab, Composite parent, String title) {
		Label label = new Label(parent, SWT.NONE);
		label.setText(title);
		label.setLayoutData(new GridData(SWT.LEFT, SWT.CENTER, false, false));
		Field field = new Field();
		field.name = title.replaceAll("\\s*:\\s*$", "");
		shapeTab.fields.add(field);
		return field;
	}
	
	private static GridData createFieldLayoutData() {
		GridData gridData = new GridData(SWT.FILL, SWT.CENTER, true, false);
		gridData.widthHint = 120;
		return gridData;
	}
	
	private Field createTextField(ShapeTab shapeTab, Composite parent, String title, String value) {
		Field field = createField(shapeTab, parent, title);
		field.text = new Text(parent, SWT.BORDER);
		field.text.setText(value);
		field.text.setLayoutData(createFieldLayoutData());
		field.text.addModifyListener(event -> validate());
		return field;
	}
	
	/*
	 * Digital level : 0 or 1
	 */
	private Field createComboField(ShapeTab shapeTab, Composite parent, String title, String value) {
		Field field = createField(shapeTab, parent, title);
		field.combo = new Combo(parent, SWT.READ_ONLY | SWT.BORDER);
		field.combo.setItems(DIGITAL_LEVELS);
		field.combo.setText(value);
		field.combo.setLayoutData(createFieldLayoutData());
		field.combo.addModifyListener(event -> validate());
		return field;
	}
	
	private static String format(double value) {
		if(value == Math.rint(value) && Math.abs(value) < 1e15) return String.valueOf((long) value);
		return String.valueOf(value);
	}
	
	private ShapeTab getSelectedShapeTab() {
		for (ShapeTab shapeTab : shapeTabs) {
			if(shapeTab.tabItem == tabFolder.getSelection()) return shapeTab;
		}
		return shapeTabs.get(0);
	}
	
	/*
	 * Error message of the values of the selected tab, null if they are valid
	 */
	private String getError() {
		ShapeTab shapeTab = getSelectedShapeTab();
		for (Field field : shapeTab.fields) {
			if(field.getValue() == null) return NLS.bind(DocometreMessages.StimulusValueNotNumber, field.name);
		}
		double from = shapeTab.from.getValue();
		double to = shapeTab.to.getValue();
		if(from < 0) return NLS.bind(DocometreMessages.StimulusValueNegative, shapeTab.from.name);
		if(to <= from) return NLS.bind(DocometreMessages.StimulusValueNotGreater, shapeTab.to.name, shapeTab.from.name);
		String error = shapeTab.getError();
		if(error != null) return error;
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
		errorImageLabel.setImage(error == null ? null : JFaceResources.getImage(Dialog.DLG_IMG_MESSAGE_ERROR));
		errorLabel.getParent().layout(true);
		Button applyButton = getButton(APPLY_ID);
		if(applyButton != null) applyButton.setEnabled(error == null);
	}
	
	@Override
	protected void buttonPressed(int buttonId) {
		if(buttonId == APPLY_ID) {
			if(getError() != null) return;
			ShapeTab shapeTab = getSelectedShapeTab();
			Combination combination = !addButton.getSelection() ? Combination.REPLACE : digital ? Combination.OR : Combination.ADD;
			applyListener.apply(shapeTab.from.getValue(), shapeTab.to.getValue(), shapeTab.getShape(), combination);
		} else super.buttonPressed(buttonId);
	}

}
