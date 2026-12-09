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
 *  - Frank Buloup - frank.buloup@univ-amu.fr - initial API and implementation [09/12/2026]
 ******************************************************************************/
package fr.univamu.ism.docometre;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Sessions order file (sessions.order) of a subject, without Eclipse dependencies : it gives
 * the order in which the sessions of the subject are run when the subject is run.
 * <p>
 * Format of the file :
 * <ul>
 * <li># starts a comment, until the end of the line : a line can be a comment or a comment can
 * follow the name of a session. Comment lines and empty lines are ignored ;</li>
 * <li>each uncommented line holds the name of a session, white spaces before and after the
 * name are ignored. Names are case sensitive ;</li>
 * <li>a session written several times is run only once (its first line is used, see
 * {@link #getDuplicateSessionsNames(String)}).</li>
 * </ul>
 * Methods modifying the content of the file keep its lines separators, its comments and the
 * white spaces around the names of the sessions.
 */
public final class SessionsOrderFile {
	
	/**
	 * Name of the sessions order file, in the folder of a subject
	 */
	public static final String NAME = "sessions.order"; //$NON-NLS-1$
	
	/**
	 * Comment character
	 */
	public static final String COMMENT = "#"; //$NON-NLS-1$
	
	/**
	 * Header of a new sessions order file
	 */
	private static final String[] HEADER = new String[] {
			"# Welcome in this sessions order file !", //$NON-NLS-1$
			"#", //$NON-NLS-1$
			"# This file gives the order in which the sessions of this subject are run when the subject is run.", //$NON-NLS-1$
			"#", //$NON-NLS-1$
			"# You can use hashtag character (#) to insert comments.", //$NON-NLS-1$
			"# Everything to the right of this hashtag will be processed as a comment.", //$NON-NLS-1$
			"#", //$NON-NLS-1$
			"# Each uncommented line holds the name of a session (names are case sensitive) :", //$NON-NLS-1$
			"# - sessions are run in the order of the lines of this file ;", //$NON-NLS-1$
			"# - a session which does not exist is skipped (a warning is displayed in the messages view) ;", //$NON-NLS-1$
			"# - a session written several times is run only once (a warning is displayed in the messages view) ;", //$NON-NLS-1$
			"# - sessions of this subject which are not in this file are not run when this subject is run.", //$NON-NLS-1$
			"#", //$NON-NLS-1$
			"# When this file contains no existing session, sessions are run in the order of the Experiments view.", //$NON-NLS-1$
			"# This file is updated when a session of this subject is renamed or deleted.", //$NON-NLS-1$
			"#", //$NON-NLS-1$
	};
	
	private SessionsOrderFile() {
	}
	
	/**
	 * Reads the content of a file in UTF-8, or in ISO-8859-1 if it is not an UTF-8 file
	 * (edited with a Latin-1 editor for example). An UTF-8 byte order mark is removed.
	 * @param file the file to read
	 * @return the content of the file
	 * @throws IOException if the file can't be read
	 */
	public static String readContent(Path file) throws IOException {
		byte[] bytes = Files.readAllBytes(file);
		String content;
		try {
			content = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
		} catch (CharacterCodingException e) {
			content = new String(bytes, StandardCharsets.ISO_8859_1);
		}
		if(content.startsWith("\uFEFF")) content = content.substring(1); //$NON-NLS-1$
		return content;
	}
	
	/**
	 * Writes the content of a sessions order file in UTF-8
	 * @param file the file to write
	 * @param content the content to write
	 * @throws IOException if the file can't be written
	 */
	public static void writeContent(Path file, String content) throws IOException {
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
	}
	
	/**
	 * @param content the content of a sessions order file
	 * @return the lines of the content, each one with its line separator (the last one may have none)
	 */
	private static List<String> splitLinesWithSeparators(String content) {
		List<String> lines = new ArrayList<>();
		int start = 0;
		for (int i = 0; i < content.length(); i++) {
			char c = content.charAt(i);
			if(c == '\n' || c == '\r') {
				if(c == '\r' && i + 1 < content.length() && content.charAt(i + 1) == '\n') i++;
				lines.add(content.substring(start, i + 1));
				start = i + 1;
			}
		}
		if(start < content.length()) lines.add(content.substring(start));
		return lines;
	}
	
	/**
	 * @param line a line, with or without its line separator
	 * @return the length of the line without its line separator
	 */
	private static int getLengthWithoutSeparator(String line) {
		int length = line.length();
		while(length > 0 && (line.charAt(length - 1) == '\n' || line.charAt(length - 1) == '\r')) length--;
		return length;
	}
	
	/**
	 * @param line a line of a sessions order file
	 * @return the name of the session of this line, without comment and surrounding white spaces : empty
	 * for a comment line or an empty line
	 */
	public static String getSessionName(String line) {
		line = line.substring(0, getLengthWithoutSeparator(line));
		int index = line.indexOf(COMMENT);
		if(index > -1) line = line.substring(0, index);
		return line.strip();
	}
	
	/**
	 * @param content the content of a sessions order file
	 * @return the names of the sessions, in the order of the file, each one only once
	 */
	public static List<String> getSessionsNames(String content) {
		Set<String> sessionsNames = new LinkedHashSet<>();
		for (String line : splitLinesWithSeparators(content)) {
			String sessionName = getSessionName(line);
			if(!sessionName.isEmpty()) sessionsNames.add(sessionName);
		}
		return new ArrayList<>(sessionsNames);
	}
	
	/**
	 * @param content the content of a sessions order file
	 * @return the names of the sessions written several times in the content, in the order of their first
	 * line, each one with its number of occurrences. Empty if there is no duplicate.
	 */
	public static Map<String, Integer> getDuplicateSessionsNames(String content) {
		Map<String, Integer> occurrences = new LinkedHashMap<>();
		for (String line : splitLinesWithSeparators(content)) {
			String sessionName = getSessionName(line);
			if(!sessionName.isEmpty()) occurrences.merge(sessionName, 1, Integer::sum);
		}
		occurrences.values().removeIf(number -> number < 2);
		return occurrences;
	}
	
	/**
	 * @param content the content of a sessions order file
	 * @param oldName the old name of a session
	 * @param newName the new name of this session
	 * @return the content in which the lines of the session oldName hold newName : comments, white spaces
	 * and lines separators are kept. Content is returned unchanged if it does not hold oldName.
	 */
	public static String renameSession(String content, String oldName, String newName) {
		StringBuilder newContent = new StringBuilder();
		for (String line : splitLinesWithSeparators(content)) {
			String sessionName = getSessionName(line);
			if(!sessionName.isEmpty() && sessionName.equals(oldName)) {
				// The name is the first not white space part of the line
				int index = line.indexOf(sessionName);
				line = line.substring(0, index) + newName + line.substring(index + sessionName.length());
			}
			newContent.append(line);
		}
		return newContent.toString();
	}
	
	/**
	 * @param content the content of a sessions order file
	 * @param name the name of a session
	 * @return the content without the lines of this session (their comments are removed too). Content is
	 * returned unchanged if it does not hold this session.
	 */
	public static String removeSession(String content, String name) {
		StringBuilder newContent = new StringBuilder();
		for (String line : splitLinesWithSeparators(content)) {
			String sessionName = getSessionName(line);
			if(!sessionName.isEmpty() && sessionName.equals(name)) continue;
			newContent.append(line);
		}
		return newContent.toString();
	}
	
	/**
	 * @param content the content of a sessions order file
	 * @param name the name of a session
	 * @return true if this session is in the content
	 */
	public static boolean containsSession(String content, String name) {
		return getSessionsNames(content).contains(name);
	}
	
	/**
	 * @param sessionsNames the names of the sessions of a subject, in the order they must be run
	 * @return the content of a new sessions order file : a commented header followed by these
	 * sessions names, one per line
	 */
	public static String createContent(List<String> sessionsNames) {
		StringBuilder content = new StringBuilder();
		for (String line : HEADER) content.append(line).append("\n"); //$NON-NLS-1$
		for (String sessionName : sessionsNames) content.append(sessionName).append("\n"); //$NON-NLS-1$
		return content.toString();
	}

}
