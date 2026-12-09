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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class SessionsOrderFileTest {
	
	private static String sampleContent() {
		return "# Sessions order of the subject\n"
			 + "\n"
			 + "Familiarisation   # first session\n"
			 + "   # learning sessions\n"
			 + "  Learning1\n"
			 + "Learning2#no space before comment\n"
			 + "Unknown\n"
			 + "Learning1 # written twice\n"
			 + "PostTest";
	}
	
	@Test
	public void commentsEmptyLinesAndDuplicatesAreIgnored() {
		assertEquals(Arrays.asList("Familiarisation", "Learning1", "Learning2", "Unknown", "PostTest"), SessionsOrderFile.getSessionsNames(sampleContent()));
	}
	
	@Test
	public void noSessionWhenOnlyComments() {
		assertTrue(SessionsOrderFile.getSessionsNames("# comment\n\n   \n  # other comment").isEmpty());
		assertTrue(SessionsOrderFile.getSessionsNames("").isEmpty());
	}
	
	@Test
	public void namesAreCaseSensitive() {
		assertEquals(Arrays.asList("Session1", "session1"), SessionsOrderFile.getSessionsNames("Session1\nsession1\n"));
		assertFalse(SessionsOrderFile.containsSession("Session1\n", "session1"));
		assertTrue(SessionsOrderFile.containsSession("Session1\n", "Session1"));
	}
	
	@Test
	public void sessionNameOfLine() {
		assertEquals("Session1", SessionsOrderFile.getSessionName("  Session1   # comment\n"));
		assertEquals("Session 1", SessionsOrderFile.getSessionName("Session 1\r\n"));
		assertEquals("", SessionsOrderFile.getSessionName("# Session1"));
		assertEquals("", SessionsOrderFile.getSessionName("   "));
	}
	
	@Test
	public void windowsAndOldMacLinesSeparatorsAreRead() {
		assertEquals(Arrays.asList("A", "B", "C"), SessionsOrderFile.getSessionsNames("A\r\nB # b\r\nC\r"));
	}
	
	@Test
	public void renameKeepsCommentsWhiteSpacesAndSeparators() {
		String content = "# header\r\n  Learning1   # first # second\r\nLearning10\r\nLearning1\r\n# Learning1\r\nLearning1";
		String expected = "# header\r\n  Training1   # first # second\r\nLearning10\r\nTraining1\r\n# Learning1\r\nTraining1";
		assertEquals(expected, SessionsOrderFile.renameSession(content, "Learning1", "Training1"));
	}
	
	@Test
	public void renameOfAbsentSessionDoesNotChangeContent() {
		assertEquals(sampleContent(), SessionsOrderFile.renameSession(sampleContent(), "Absent", "Other"));
		assertEquals(sampleContent(), SessionsOrderFile.renameSession(sampleContent(), "learning1", "Other"));
	}
	
	@Test
	public void removeDeletesAllLinesOfSession() {
		String expected = "# Sessions order of the subject\n"
				 + "\n"
				 + "Familiarisation   # first session\n"
				 + "   # learning sessions\n"
				 + "Learning2#no space before comment\n"
				 + "Unknown\n"
				 + "PostTest";
		assertEquals(expected, SessionsOrderFile.removeSession(sampleContent(), "Learning1"));
		assertEquals("A\n", SessionsOrderFile.removeSession("A\nB", "B"));
		assertEquals(sampleContent(), SessionsOrderFile.removeSession(sampleContent(), "Absent"));
	}
	
	@Test
	public void createdContentHasCommentedHeaderAndSessions() {
		List<String> sessionsNames = Arrays.asList("Session1", "Session2", "Session10");
		String content = SessionsOrderFile.createContent(sessionsNames);
		assertTrue(content.startsWith("#"));
		assertTrue(content.endsWith("Session1\nSession2\nSession10\n"));
		assertEquals(sessionsNames, SessionsOrderFile.getSessionsNames(content));
	}
	
	@Test
	public void duplicateSessionsNamesAreGivenWithTheirNumberOfOccurrences() {
		Map<String, Integer> expected = new LinkedHashMap<>();
		expected.put("Learning1", 2);
		assertEquals(expected, SessionsOrderFile.getDuplicateSessionsNames(sampleContent()));
		String content = "B\r\nA # first\r\n  B\r\n#A\r\nA\r\nb\r\nB # third";
		expected = new LinkedHashMap<>();
		expected.put("B", 3);
		expected.put("A", 2);
		Map<String, Integer> duplicates = SessionsOrderFile.getDuplicateSessionsNames(content);
		assertEquals(expected, duplicates);
		// Order of the first occurrences
		assertEquals(Arrays.asList("B", "A"), List.copyOf(duplicates.keySet()));
		assertTrue(SessionsOrderFile.getDuplicateSessionsNames("A\nB\n# A\n").isEmpty());
		assertTrue(SessionsOrderFile.getDuplicateSessionsNames("").isEmpty());
	}
	
	@Test
	public void fileIsReadInUTF8OrLatin1AndWrittenInUTF8(@TempDir Path folder) throws Exception {
		Path file = folder.resolve(SessionsOrderFile.NAME);
		String content = "Séance1 # première\nSéance2\n";
		Files.write(file, content.getBytes(StandardCharsets.ISO_8859_1));
		assertEquals(content, SessionsOrderFile.readContent(file));
		SessionsOrderFile.writeContent(file, content);
		assertEquals(content, new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
		assertEquals(content, SessionsOrderFile.readContent(file));
		// Byte order mark is removed
		Files.write(file, ("﻿" + content).getBytes(StandardCharsets.UTF_8));
		assertEquals(Arrays.asList("Séance1", "Séance2"), SessionsOrderFile.getSessionsNames(SessionsOrderFile.readContent(file)));
	}

}
