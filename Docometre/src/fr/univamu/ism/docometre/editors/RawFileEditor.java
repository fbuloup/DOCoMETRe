package fr.univamu.ism.docometre.editors;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.util.List;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.Platform;
import org.eclipse.jface.text.Document;
import org.eclipse.jface.text.ITextListener;
import org.eclipse.jface.text.ITextOperationTarget;
import org.eclipse.jface.text.TextEvent;
import org.eclipse.jface.text.TextViewerUndoManager;
import org.eclipse.jface.text.source.CompositeRuler;
import org.eclipse.jface.text.source.LineNumberRulerColumn;
import org.eclipse.jface.text.source.SourceViewer;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CaretEvent;
import org.eclipse.swt.custom.CaretListener;
import org.eclipse.swt.custom.StyledText;
import org.eclipse.swt.events.KeyAdapter;
import org.eclipse.swt.events.KeyEvent;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.ui.IEditorInput;
import org.eclipse.ui.IEditorSite;
import org.eclipse.ui.IWorkbenchPartReference;
import org.eclipse.ui.PartInitException;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.part.EditorPart;

import fr.univamu.ism.docometre.Activator;
import fr.univamu.ism.docometre.DocometreApplication;
import fr.univamu.ism.docometre.PartListenerAdapter;
import fr.univamu.ism.docometre.ThemeColors;
import fr.univamu.ism.docometre.dialogs.FindDialog;
import fr.univamu.ism.docometre.preferences.GeneralPreferenceConstants;

/**
 * Raw file page (text of the file) of the text files editors (parameters and images files)
 */
public class RawFileEditor extends EditorPart implements TextFileEditorPage {
	
	private SourceViewer sourceViewer;
	private PartListenerAdapter partListenerAdapter;
	private LineNumberRulerColumn lineNumberRulerColumn;
	private int fontSize;
	private TextFileEditor textFileEditor;
	private StringBuffer content;
	private TextViewerUndoManager textViewerUndoManager;
	
	public RawFileEditor(TextFileEditor textFileEditor) {
		this.textFileEditor = textFileEditor;
	}

	@Override
	public void doSave(IProgressMonitor monitor) {

	}

	@Override
	public void doSaveAs() {

	}

	@Override
	public void init(IEditorSite site, IEditorInput input) throws PartInitException {
		setInput(input);
		setSite(site);
	}

	@Override
	public boolean isDirty() {
		return false;
	}

	@Override
	public boolean isSaveAsAllowed() {
		return false;
	}

	@Override
	public void createPartControl(Composite parent) {
		try {
			
			readFile();
			
			Document document = textFileEditor.getDocument();
			CompositeRuler lineAnnotationRuler = new CompositeRuler();
			lineNumberRulerColumn = new LineNumberRulerColumn();
			lineAnnotationRuler.addDecorator(0, lineNumberRulerColumn);
			sourceViewer = new SourceViewer(parent, lineAnnotationRuler, null, true, SWT.V_SCROLL | SWT.H_SCROLL);
			// Same font as the code editors, its size can be changed with Ctrl + "+" and Ctrl + "-"
			fontSize = Activator.getDefault().getPreferenceStore().getInt(GeneralPreferenceConstants.EDITORS_FONT_SIZE);
			setFontSize(fontSize);
			ThemeColors.useTextColors(lineNumberRulerColumn, sourceViewer.getTextWidget());
			sourceViewer.setDocument(document);
			document.set(content.toString());
			
			textViewerUndoManager = new TextViewerUndoManager(Activator.getDefault().getPreferenceStore().getInt(GeneralPreferenceConstants.PREF_UNDO_LIMIT));
			sourceViewer.setUndoManager(textViewerUndoManager);
			textViewerUndoManager.connect(sourceViewer);
//			textViewerUndoManager.reset();
			
			sourceViewer.addTextListener(new ITextListener() {
				@Override
				public void textChanged(TextEvent event) {
					textFileEditor.setDirty(true);
				}
			});
			
			sourceViewer.getTextWidget().addKeyListener(new KeyAdapter() {
				@Override
				public void keyPressed(KeyEvent event) {
					if(((event.stateMask & SWT.MOD1) == SWT.MOD1) && event.keyCode == 'f') {
						FindDialog.getInstance().setTextViewer(sourceViewer);
						FindDialog.getInstance().open();
					} else if(isRedoKeyPress(event)) {
						sourceViewer.doOperation(ITextOperationTarget.REDO);
					} else if(isUndoKeyPress(event)) {
						sourceViewer.doOperation(ITextOperationTarget.UNDO);
					}
					// Font size : "=" (or "+" with shift) and "-" keys, or "+" and "-" keys of the keypad, as in the code editors
					if(((event.stateMask & SWT.MOD1) == SWT.MOD1) && (event.keyCode == '=' || event.keyCode == '+' || event.keyCode == SWT.KEYPAD_ADD)) {
						setFontSize(fontSize + 1);
					} else if(((event.stateMask & SWT.MOD1) == SWT.MOD1) && (event.keyCode == '-' || event.keyCode == SWT.KEYPAD_SUBTRACT)) {
						setFontSize(fontSize > 2 ? fontSize - 1 : 1);
					}
				}
				
				private boolean isRedoKeyPress(KeyEvent e) {
					boolean redo = false;
					if(Platform.getOS().equals(Platform.OS_MACOSX)) {
						boolean stateMask = ((e.stateMask & (SWT.MOD1 | SWT.SHIFT)) == (SWT.MOD1 | SWT.SHIFT));
						redo = stateMask && ((e.keyCode == 'z') || (e.keyCode == 'Z'));
					} else redo = ((e.stateMask & SWT.MOD1) == SWT.MOD1) && ((e.keyCode == 'y') || (e.keyCode == 'Y'));
					return redo;
				}

				private boolean isUndoKeyPress(KeyEvent e) {
					boolean stateMask = (e.stateMask & SWT.MOD1) == SWT.MOD1;
					boolean undo = stateMask && ((e.keyCode == 'z') || (e.keyCode == 'Z'));
					return undo;
				}
			});
			sourceViewer.getTextWidget().addCaretListener(new CaretListener() {
				@Override
				public void caretMoved(CaretEvent event) {
					FindDialog.getInstance().resetOffset(sourceViewer, event.caretOffset);
				}
			});
			
			partListenerAdapter = new PartListenerAdapter() {
				@Override
				public void partClosed(IWorkbenchPartReference partRef) {
					if(partRef.getPart(false) == textFileEditor) {
						PlatformUI.getWorkbench().getActiveWorkbenchWindow().getActivePage().removePartListener(partListenerAdapter);
					}
				}
				
				@Override
				public void partActivated(IWorkbenchPartReference partRef) {
					update(partRef);
				}
				
				@Override
				public void partBroughtToTop(IWorkbenchPartReference partRef) {
					update(partRef);
				}
				
				private void update(IWorkbenchPartReference partRef) {
					if(partRef.getPart(false) == textFileEditor) FindDialog.getInstance().setTextViewer(sourceViewer);
				}
			};
			PlatformUI.getWorkbench().getActiveWorkbenchWindow().getActivePage().addPartListener(partListenerAdapter);
			
			sourceViewer.getTextWidget().setCaretOffset(document.getLength());
			
		} catch (IOException e) {
			e.printStackTrace();
			Activator.logErrorMessageWithCause(e);
		}

	}
	
	/*
	 * Font of the text and of the lines numbers (fonts are cached and disposed by the application)
	 */
	private void setFontSize(int newFontSize) {
		fontSize = newFontSize;
		sourceViewer.getTextWidget().setFont(DocometreApplication.getFont(DocometreApplication.COURIER_NEW_BOLD, fontSize));
		lineNumberRulerColumn.setFont(DocometreApplication.getFont(DocometreApplication.COURIER_NEW_BOLD, fontSize));
		((Composite) sourceViewer.getControl()).layout(true);
	}

	@Override
	public void setFocus() {
		sourceViewer.getTextWidget().setFocus();
	}

	/**
	 * Replaces the content of the document by the content of the file changed on disk (see TextFileEditor),
	 * keeping the caret position and the visible lines as far as possible. Undo history is cleared.
	 * @param newContent the new content
	 */
	public void setContent(String newContent) {
		StyledText textWidget = sourceViewer.getTextWidget();
		int caretOffset = textWidget.getCaretOffset();
		int topIndex = sourceViewer.getTopIndex();
		textFileEditor.getDocument().set(newContent);
		if(textViewerUndoManager != null) textViewerUndoManager.reset();
		textWidget.setCaretOffset(Math.min(caretOffset, textWidget.getCharCount()));
		sourceViewer.setTopIndex(topIndex);
	}

	@Override
	public void update() {
//		try {
//			readFile();
//			textFileEditor.getDocument().set(content.toString());
//		} catch (IOException e) {
//			Activator.logErrorMessageWithCause(e);
//			e.printStackTrace();
//		}
		
	}
	
	private void readFile() throws IOException {
		IFile file = (IFile) ((ResourceEditorInput)getEditorInput()).getObject();
		List<String> lines = TextFileEditor.readLines(FileSystems.getDefault().getPath(file.getLocation().toOSString()));
		content = new StringBuffer();
		int lineNumber = 1;
		for (String line : lines) {
			content.append(line);
			if(lineNumber < lines.size()) {
				content.append("\n");
				lineNumber++;
			}
		}
	}

}
