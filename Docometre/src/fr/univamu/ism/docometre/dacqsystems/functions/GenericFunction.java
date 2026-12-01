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

import java.util.regex.Matcher;

import org.eclipse.jface.dialogs.TitleAreaDialog;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.ModifyEvent;
import org.eclipse.swt.events.ModifyListener;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Text;

import fr.univamu.ism.docometre.DocometreMessages;
import fr.univamu.ism.docometre.analyse.MathEngineFactory;
import fr.univamu.ism.docometre.dacqsystems.DACQConfiguration;
import fr.univamu.ism.docometre.dacqsystems.Process;
import fr.univamu.ism.docometre.dacqsystems.adwin.ADWinDACQConfiguration;
import fr.univamu.ism.docometre.dacqsystems.arduinouno.ArduinoUnoDACQConfiguration;
import fr.univamu.ism.docometre.dacqsystems.arduinouno.ArduinoUnoDACQConfigurationProperties;
import fr.univamu.ism.docometre.scripteditor.actions.FunctionFactory;
import fr.univamu.ism.process.Function;
import fr.univamu.ism.process.Script;

public class GenericFunction extends Function {
	
	public static String lastTrialsList = "1:10,15,20:25";
	
	public static String UNO_DEFAULT_INDENT = "";
	public static String UNO_FINALIZE_INDENT = "";
	
	private static final long serialVersionUID = 1L;
	
	/**
	 * Arduino : property of the function file for the board of the DACQ configuration, if the file defines it :
	 * <ul>
	 * <li>Portenta Machine Control : the key suffixed by "_PMC" (e.g. FUNCTION_CODE_PMC), its inputs and outputs are not
	 * read or written with analogRead(), digitalWrite()... ;</li>
	 * <li>Uno R3 : the key suffixed by "_R3" (e.g. FUNCTION_CODE_R3), its messages are sent with Serial (no
	 * globalSerialMessage, which exists on the ARM boards only).</li>
	 * </ul>
	 * Otherwise the key itself.
	 */
	public static String getArduinoProperty(Object context, String functionFileName, String key, DACQConfiguration dacqConfiguration) {
		if(dacqConfiguration != null) {
			String revision = dacqConfiguration.getProperty(ArduinoUnoDACQConfigurationProperties.REVISION);
			String suffix = null;
			if(ArduinoUnoDACQConfigurationProperties.isPMC(revision)) suffix = "_PMC";
			else if(!ArduinoUnoDACQConfigurationProperties.isARM(revision)) suffix = "_R3";
			if(suffix != null) {
				String boardProperty = FunctionFactory.getProperty(context, functionFileName, key + suffix);
				if(boardProperty != null && !boardProperty.isEmpty()) return boardProperty;
			}
		}
		return FunctionFactory.getProperty(context, functionFileName, key);
	}
	
	public static String getCommentedCode(GenericFunction genericFunction, Object context) {
		String commentChar = "";
		if(context instanceof Process) {
			Process process = (Process)context;
			DACQConfiguration dacqConfiguration = process.getDACQConfiguration();
			if(dacqConfiguration instanceof ADWinDACQConfiguration) commentChar = "REM";
			if(dacqConfiguration instanceof ArduinoUnoDACQConfiguration) commentChar = "//";
		}
		if(context instanceof Script) { 
			if(MathEngineFactory.isMatlab()) commentChar = "%";
			if(MathEngineFactory.isPython()) commentChar = "#";
		}
		String comment = genericFunction.getDescription(context);
		if(comment == null) comment = "";
		comment = comment.replaceAll("\\R", Matcher.quoteReplacement("\n" + commentChar + " "));
		return commentChar + " NOT ACTIVATED (COMMENTED) - " + comment + "\n" ;
	}
	
	protected boolean checkPreBuildGUI(TitleAreaDialog titleAreaDialog, Composite container, int hIndent, Object context) {
		
		if(context instanceof Script) {
			if(!MathEngineFactory.getMathEngine().isStarted()) {
				titleAreaDialog.setErrorMessage(DocometreMessages.PleaseStartMathEngineFirst);
				Label errorLabel = new Label(container, SWT.NORMAL);
				errorLabel.setLayoutData(new GridData(SWT.CENTER, SWT.CENTER, true, true, hIndent, 1));
				errorLabel.setText(DocometreMessages.PleaseStartMathEngineFirst);
				return false;
			}
		}
		
		return true;
		
	}
	
	protected void addCommentField(Composite parent, int horSpan, Object context) {
		Label commentLabel = new Label((Composite) parent, SWT.NORMAL);
		commentLabel.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));
		commentLabel.setText(DocometreMessages.Comment);
		
		Text commentText = new Text((Composite) parent, SWT.BORDER);
		commentText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, horSpan, 1));
		commentText.setText(getName(context));
		commentText.addModifyListener(new ModifyListener() {
			@Override
			public void modifyText(ModifyEvent e) {
				getTransientProperties().put(Function.commentKey, commentText.getText());
			}
		});
	}
	
	@Override
	public String getTitle(Object process) {
		if(!(process instanceof Process || process instanceof Script)) return "";
		return FunctionFactory.getProperty(process, getFunctionFileName(), FunctionFactory.MENU_TITLE, false);
	}
	
	@Override
	public String getDescription(Object process) {
		if(!(process instanceof Process || process instanceof Script)) return "";
		return FunctionFactory.getProperty(process, getFunctionFileName(), FunctionFactory.DESCRIPTION, false);
	}
	
}
