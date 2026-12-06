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
 *  - Frank Buloup - frank.buloup@univ-amu.fr - initial API and implementation [06/12/2026]
 ******************************************************************************/
package fr.univamu.ism.docometre;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.URIUtil;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.MessageDialogWithToggle;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.osgi.service.datalocation.Location;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.PlatformUI;
import org.osgi.framework.Bundle;
import org.osgi.framework.Version;

import fr.univamu.ism.docometre.preferences.GeneralPreferenceConstants;

/*
 * Detects the plug-ins loaded in several versions which differ only by their qualifier
 * (e.g. PythonController 1.0.0.202611291600 and 1.0.0.202604132030).
 * Such duplicates are remains of old updates, left in configuration/org.eclipse.equinox.simpleconfigurator/bundles.info :
 * a class may then be loaded from two plug-ins (e.g. Python engine start failure).
 * Plug-ins of the platform legitimately loaded in several versions (e.g. jakarta.annotation-api 1.3.5 and 2.1.1)
 * differ by their major, minor or micro version and are not reported.
 */
public final class DuplicateBundlesChecker {
	
	public static final String HELP_RESOURCE = "/DocometreHelp/html/troubleshoots/docometre.html#duplicatebundles"; //$NON-NLS-1$
	
	// Symbolic name -> versions, most recent first
	private static Map<String, List<Version>> duplicateBundles;
	
	private DuplicateBundlesChecker() {
	}
	
	/*
	 * Looks for duplicates among the plug-ins installed in the framework (done once)
	 */
	public static synchronized Map<String, List<Version>> getDuplicateBundles() {
		if(duplicateBundles != null) return duplicateBundles;
		Map<String, List<Version>> versionsBySymbolicName = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
		for (Bundle bundle : Activator.getDefault().getBundle().getBundleContext().getBundles()) {
			if(bundle.getState() == Bundle.UNINSTALLED || bundle.getSymbolicName() == null) continue;
			versionsBySymbolicName.computeIfAbsent(bundle.getSymbolicName(), key -> new ArrayList<>()).add(bundle.getVersion());
		}
		duplicateBundles = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
		for (Map.Entry<String, List<Version>> entry : versionsBySymbolicName.entrySet()) {
			List<Version> versions = entry.getValue();
			if(versions.size() < 2) continue;
			List<Version> duplicates = new ArrayList<>();
			for (Version version : versions) {
				for (Version otherVersion : versions) {
					if(version != otherVersion && sameVersionWithoutQualifier(version, otherVersion)) {
						duplicates.add(version);
						break;
					}
				}
			}
			if(duplicates.isEmpty()) continue;
			duplicates.sort(Comparator.reverseOrder());
			duplicateBundles.put(entry.getKey(), duplicates);
		}
		return duplicateBundles;
	}
	
	private static boolean sameVersionWithoutQualifier(Version version1, Version version2) {
		return version1.getMajor() == version2.getMajor() && version1.getMinor() == version2.getMinor() && version1.getMicro() == version2.getMicro();
	}
	
	public static boolean hasDuplicateBundles() {
		return !getDuplicateBundles().isEmpty();
	}
	
	/*
	 * Message listing the duplicates, null if there is none
	 */
	public static String getMessage() {
		if(!hasDuplicateBundles()) return null;
		StringBuilder list = new StringBuilder();
		for (Map.Entry<String, List<Version>> entry : getDuplicateBundles().entrySet()) {
			list.append("  ").append(entry.getKey()).append(" : "); //$NON-NLS-1$ //$NON-NLS-2$
			for (int i = 0; i < entry.getValue().size(); i++) {
				if(i > 0) list.append(", "); //$NON-NLS-1$
				list.append(entry.getValue().get(i));
			}
			list.append("\n"); //$NON-NLS-1$
		}
		return NLS.bind(DocometreMessages.DuplicateBundlesMessage, list.toString(), getBundlesInfoPath());
	}
	
	/*
	 * Path of the file listing the plug-ins loaded at start (bundles.info)
	 */
	public static String getBundlesInfoPath() {
		String bundlesInfo = "org.eclipse.equinox.simpleconfigurator" + File.separator + "bundles.info"; //$NON-NLS-1$ //$NON-NLS-2$
		try {
			Location location = Platform.getConfigurationLocation();
			if(location != null && location.getURL() != null) {
				File configurationFolder = URIUtil.toFile(URIUtil.toURI(location.getURL()));
				if(configurationFolder != null) return new File(configurationFolder, bundlesInfo).getAbsolutePath();
			}
		} catch (Exception e) {
			// Relative path below
		}
		return "configuration" + File.separator + bundlesInfo; //$NON-NLS-1$
	}
	
	/*
	 * Logs the duplicates in the messages view as a warning
	 */
	public static void logWarning() {
		String message = getMessage();
		if(message != null) Activator.logWarningMessage(message);
	}
	
	/*
	 * Shows the duplicates in a dialog, unless the user asked not to show it again
	 */
	public static void openDialog(Shell shell) {
		String message = getMessage();
		if(message == null) return;
		IPreferenceStore preferenceStore = Activator.getDefault().getPreferenceStore();
		if(!preferenceStore.getBoolean(GeneralPreferenceConstants.SHOW_DUPLICATE_BUNDLES_DIALOG)) return;
		LinkedHashMap<String, Integer> buttons = new LinkedHashMap<>();
		buttons.put(IDialogConstants.OK_LABEL, IDialogConstants.OK_ID);
		buttons.put(IDialogConstants.HELP_LABEL, IDialogConstants.HELP_ID);
		MessageDialogWithToggle dialog = new MessageDialogWithToggle(shell, DocometreMessages.DuplicateBundlesDialogTitle, null, message, 
				MessageDialog.WARNING, buttons, 0, DocometreMessages.DuplicateBundlesDoNotShowAgain, false);
		dialog.open();
		if(dialog.getToggleState()) preferenceStore.setValue(GeneralPreferenceConstants.SHOW_DUPLICATE_BUNDLES_DIALOG, false);
		if(dialog.getReturnCode() == IDialogConstants.HELP_ID) PlatformUI.getWorkbench().getHelpSystem().displayHelpResource(HELP_RESOURCE);
	}

}
