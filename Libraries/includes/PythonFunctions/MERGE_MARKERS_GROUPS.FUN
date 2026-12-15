MENU_TITLE = Merge markers groups
DESCRIPTION = Create a markers group that merges two markers groups, sorted by time for each trial, with a choice for duplicates (keep both, keep the first group marker or mean)
MENU_TITLE_FR = Fusion de groupes de marqueurs
MENU_TITLE_PL = Scalanie grup znaczników
DESCRIPTION_FR = Crée un groupe de marqueurs qui fusionne deux groupes de marqueurs, triés par temps pour chaque essai, avec un choix pour les doublons (garder les deux, garder celui du premier groupe ou moyenne)
DESCRIPTION_PL = Tworzy grupę znaczników scalającą dwie grupy znaczników, posortowane według czasu dla każdej próby, z wyborem dla duplikatów (zachowaj oba, zachowaj znacznik pierwszej grupy lub średnia)

# Now start specific python function 
FUNCTION_CODE = # Merge two markers groups into a new markers group, sorted by time for each trial\n\
import numpy;\n\
from datetime import datetime;\n\
signalSizes = docometre.experiments['inputSignal.Values'].shape; # signalSizes[0] : trials number - signalSizes[1] : samples number\n\
nbMarkersGroups = 0;\n\
if 'inputSignal.NbMarkersGroups' in docometre.experiments.keys():\n\
\tnbMarkersGroups = int(docometre.experiments['inputSignal.NbMarkersGroups']);\n\
existingLabels = [];\n\
if nbMarkersGroups > 0:\n\
\texistingLabels = list(docometre.experiments['inputSignal.MarkersGroupsLabels']);\n\
if not('mergedLabel' in existingLabels):\n\
\t# Markers groups values : one row per marker [trial number, time, value]\n\
\tfirstValues = numpy.reshape(docometre.experiments['firstMarkers_Values'], (-1, 3));\n\
\tsecondValues = numpy.reshape(docometre.experiments['secondMarkers_Values'], (-1, 3));\n\
\ttolerance = float(mergeTolerance);\n\
\tmergedValues = numpy.zeros((0, 3));\n\
\tnbDuplicates = 0;\n\
\tfor trialIndex in numpy.r_[trialsList]:\n\
\t\tif trialIndex < 0 or trialIndex >= signalSizes[0]: continue;\n\
\t\t# Markers of current trial sorted by time, markers without time removed\n\
\t\ttrialFirst = firstValues[firstValues[:, 0] == trialIndex + 1];\n\
\t\ttrialFirst = trialFirst[~numpy.isnan(trialFirst[:, 1])];\n\
\t\ttrialFirst = trialFirst[numpy.argsort(trialFirst[:, 1], kind = 'stable')];\n\
\t\ttrialSecond = secondValues[secondValues[:, 0] == trialIndex + 1];\n\
\t\ttrialSecond = trialSecond[~numpy.isnan(trialSecond[:, 1])];\n\
\t\ttrialSecond = trialSecond[numpy.argsort(trialSecond[:, 1], kind = 'stable')];\n\
\t\tkeepSecond = numpy.ones(trialSecond.shape[0], dtype = bool);\n\
\t\tusedFirst = numpy.zeros(trialFirst.shape[0], dtype = bool);\n\
\t\t# Duplicate : a second group marker within the tolerance of an unused first group marker (the nearest one)\n\
\t\tfor secondIndex in range(trialSecond.shape[0]):\n\
\t\t\tcandidates = numpy.where((numpy.abs(trialFirst[:, 1] - trialSecond[secondIndex, 1]) <= tolerance) & ~usedFirst)[0];\n\
\t\t\tif candidates.size == 0: continue;\n\
\t\t\tnbDuplicates = nbDuplicates + 1;\n\
\t\t\tfirstIndex = candidates[numpy.argmin(numpy.abs(trialFirst[candidates, 1] - trialSecond[secondIndex, 1]))];\n\
\t\t\tusedFirst[firstIndex] = True;\n\
\t\t\tif 'duplicatesMode' == 'KeepBoth': continue;\n\
\t\t\tkeepSecond[secondIndex] = False;\n\
\t\t\tif 'duplicatesMode' == 'Mean':\n\
\t\t\t\ttrialFirst[firstIndex, 1:3] = (trialFirst[firstIndex, 1:3] + trialSecond[secondIndex, 1:3]) / 2.0;\n\
\t\t# Merged markers sorted by time : first group markers come first at equal times\n\
\t\ttrialMerged = numpy.vstack([trialFirst, trialSecond[keepSecond]]);\n\
\t\ttrialMerged = trialMerged[numpy.argsort(trialMerged[:, 1], kind = 'stable')];\n\
\t\tmergedValues = numpy.vstack([mergedValues, trialMerged]);\n\
\t# Create merged markers group\n\
\tdocometre.experiments['inputSignal.MarkersGroup_mergedLabel_Values'] = mergedValues;\n\
\texistingLabels.append('mergedLabel');\n\
\tdocometre.experiments['inputSignal.MarkersGroupsLabels'] = existingLabels;\n\
\tdocometre.experiments['inputSignal.NbMarkersGroups'] = nbMarkersGroups + 1;\n\
\tif nbDuplicates > 0:\n\
\t\tmessage = datetime.now().strftime('%Y-%m-%d %H:%M:%S:%f')[:-3] + ' - From Merge Markers Groups function -> ' + str(nbDuplicates) + ' duplicates (tolerance ' + str(tolerance) + ' s, duplicatesMode) : mergedLabel (inputSignal)';\n\
\t\tif 'ErrorMessages' in docometre.experiments.keys():\n\
\t\t\tdocometre.experiments['ErrorMessages'] = docometre.experiments['ErrorMessages'] + '|' + message;\n\
\t\telse:\n\
\t\t\tdocometre.experiments['ErrorMessages'] = message;\n\
\tif not('createdOrModifiedChannels' in docometre.experiments.keys()):\n\
\t\tdocometre.experiments['createdOrModifiedChannels'] = 'inputSignal';\n\
\telse:\n\
\t\tdocometre.experiments['createdOrModifiedChannels'] = docometre.experiments['createdOrModifiedChannels'] + ':inputSignal';\n\
else:\n\
\tmessage = datetime.now().strftime('%Y-%m-%d %H:%M:%S:%f')[:-3] + ' - From Merge Markers Groups function -> A markers group with this label already exists : mergedLabel (inputSignal)';\n\
\tif 'ErrorMessages' in docometre.experiments.keys():\n\
\t\tdocometre.experiments['ErrorMessages'] = docometre.experiments['ErrorMessages'] + '|' + message;\n\
\telse:\n\
\t\tdocometre.experiments['ErrorMessages'] = message;\n
