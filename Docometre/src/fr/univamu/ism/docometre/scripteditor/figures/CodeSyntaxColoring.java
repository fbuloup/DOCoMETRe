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
 *  - Frank Buloup - frank.buloup@univ-amu.fr - initial API and implementation [02/12/2026]
 ******************************************************************************/
package fr.univamu.ism.docometre.scripteditor.figures;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.eclipse.jface.text.Document;
import org.eclipse.jface.text.IDocumentPartitioner;
import org.eclipse.jface.text.ITypedRegion;
import org.eclipse.jface.text.TextPresentation;
import org.eclipse.jface.text.TextUtilities;
import org.eclipse.jface.text.presentation.IPresentationReconciler;
import org.eclipse.jface.text.presentation.IPresentationRepairer;
import org.eclipse.jface.text.rules.FastPartitioner;
import org.eclipse.jface.text.source.SourceViewerConfiguration;
import org.eclipse.swt.custom.StyleRange;

import fr.univamu.ism.docometre.Activator;
import fr.univamu.ism.docometre.analyse.MathEngineFactory;
import fr.univamu.ism.docometre.analyse.matlabeditor.MatlabRulesPartitionScanner;
import fr.univamu.ism.docometre.analyse.matlabeditor.MatlabSourceViewerConfiguration;
import fr.univamu.ism.docometre.analyse.pythoneditor.PythonRulesPartitionScanner;
import fr.univamu.ism.docometre.analyse.pythoneditor.PythonSourceViewerConfiguration;
import fr.univamu.ism.docometre.dacqsystems.adwin.ADWinProcess;
import fr.univamu.ism.docometre.dacqsystems.adwin.ui.processeditor.ADBasicRulesPartitionScanner;
import fr.univamu.ism.docometre.dacqsystems.adwin.ui.processeditor.ADBasicSourceViewerConfiguration;
import fr.univamu.ism.docometre.dacqsystems.arduinouno.ArduinoUnoProcess;
import fr.univamu.ism.docometre.dacqsystems.arduinouno.ui.processeditor.ArduinoUnoRulesPartitionScanner;
import fr.univamu.ism.docometre.dacqsystems.arduinouno.ui.processeditor.ArduinoUnoSourceViewerConfiguration;
import fr.univamu.ism.process.Script;

/**
 * Syntax coloring of a piece of code outside any source viewer (e.g. in a tooltip) : 
 * same partitions and same colors as in the source code page of the process or of 
 * the data processing script.
 */
public final class CodeSyntaxColoring {
	
	private CodeSyntaxColoring() {
	}
	
	/**
	 * Computes the style ranges of a piece of code
	 * @param code the code
	 * @param context the ADwin or Arduino Uno process, or the data processing script (Matlab or Python according to math engine preference)
	 * @param fontSize the font size of the colored tokens
	 * @return the style ranges, sorted and not overlapping, empty if language is unknown
	 */
	public static StyleRange[] getStyleRanges(String code, Object context, int fontSize) {
		List<StyleRange> styleRanges = new ArrayList<StyleRange>();
		if(code == null || code.isEmpty()) return new StyleRange[0];
		IDocumentPartitioner documentPartitioner = null;
		SourceViewerConfiguration sourceViewerConfiguration = null;
		if(context instanceof ADWinProcess) {
			documentPartitioner = new FastPartitioner(new ADBasicRulesPartitionScanner(), ADBasicRulesPartitionScanner.PARTITIONS);
			sourceViewerConfiguration = new ADBasicSourceViewerConfiguration(fontSize);
		} else if(context instanceof ArduinoUnoProcess) {
			documentPartitioner = new FastPartitioner(new ArduinoUnoRulesPartitionScanner(), ArduinoUnoRulesPartitionScanner.PARTITIONS);
			sourceViewerConfiguration = new ArduinoUnoSourceViewerConfiguration(fontSize);
		} else if(context instanceof Script) {
			if(MathEngineFactory.isPython()) {
				documentPartitioner = new FastPartitioner(new PythonRulesPartitionScanner(), PythonRulesPartitionScanner.PARTITIONS);
				sourceViewerConfiguration = new PythonSourceViewerConfiguration(fontSize);
			} else if(MathEngineFactory.isMatlab()) {
				documentPartitioner = new FastPartitioner(new MatlabRulesPartitionScanner(), MatlabRulesPartitionScanner.PARTITIONS);
				sourceViewerConfiguration = new MatlabSourceViewerConfiguration(fontSize);
			}
		}
		if(documentPartitioner == null || sourceViewerConfiguration == null) return new StyleRange[0];
		Document document = new Document(code);
		document.setDocumentPartitioner(documentPartitioner);
		documentPartitioner.connect(document);
		try {
			// Configurations don't use the source viewer to create their presentation reconciler
			IPresentationReconciler presentationReconciler = sourceViewerConfiguration.getPresentationReconciler(null);
			String partitioning = sourceViewerConfiguration.getConfiguredDocumentPartitioning(null);
			TextPresentation textPresentation = new TextPresentation();
			// Partitions are in document order : style ranges are added in this order too
			ITypedRegion[] regions = TextUtilities.computePartitioning(document, partitioning, 0, document.getLength(), false);
			for (ITypedRegion region : regions) {
				IPresentationRepairer presentationRepairer = presentationReconciler.getRepairer(region.getType());
				if(presentationRepairer == null) continue;
				presentationRepairer.setDocument(document);
				presentationRepairer.createPresentation(textPresentation, region);
			}
			Iterator<?> iterator = textPresentation.getAllStyleRangeIterator();
			while (iterator.hasNext()) styleRanges.add((StyleRange) iterator.next());
		} catch (Exception e) {
			e.printStackTrace();
			Activator.logErrorMessageWithCause(e);
			styleRanges.clear();
		} finally {
			documentPartitioner.disconnect();
		}
		styleRanges.sort((styleRange1, styleRange2) -> Integer.compare(styleRange1.start, styleRange2.start));
		return styleRanges.toArray(new StyleRange[styleRanges.size()]);
	}

}
