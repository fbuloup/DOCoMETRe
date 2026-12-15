MENU_TITLE = Merge markers groups
DESCRIPTION = Create a markers group that merges two markers groups, sorted by time for each trial, with a choice for duplicates (keep both, keep the first group marker or mean)
MENU_TITLE_FR = Fusion de groupes de marqueurs
MENU_TITLE_PL = Scalanie grup znaczników
DESCRIPTION_FR = Crée un groupe de marqueurs qui fusionne deux groupes de marqueurs, triés par temps pour chaque essai, avec un choix pour les doublons (garder les deux, garder celui du premier groupe ou moyenne)
DESCRIPTION_PL = Tworzy grupę znaczników scalającą dwie grupy znaczników, posortowane według czasu dla każdej próby, z wyborem dla duplikatów (zachowaj oba, zachowaj znacznik pierwszej grupy lub średnia)

# Now start specific matlab function 
FUNCTION_CODE = % Merge two markers groups into a new markers group, sorted by time for each trial\n\
signalSizes = size(inputSignal.Values); % signalSizes(1) : trials number - signalSizes(2) : samples number\n\
nbMarkersGroups = 0;\n\
if isfield(inputSignal, 'NbMarkersGroups')\n\
\tnbMarkersGroups = double(inputSignal.NbMarkersGroups);\n\
end\n\
existingLabels = {};\n\
if nbMarkersGroups > 0\n\
\texistingLabels = reshape(cellstr(inputSignal.MarkersGroupsLabels), 1, []);\n\
end\n\
if ~any(strcmp(existingLabels, 'mergedLabel'))\n\
\t% Markers groups values : one row per marker [trial number, time, value]\n\
\tfirstValues = firstMarkers_Values;\n\
\tif isempty(firstValues)\n\
\t\tfirstValues = zeros(0, 3);\n\
\tend\n\
\tsecondValues = secondMarkers_Values;\n\
\tif isempty(secondValues)\n\
\t\tsecondValues = zeros(0, 3);\n\
\tend\n\
\ttolerance = mergeTolerance;\n\
\tmergedValues = zeros(0, 3);\n\
\tnbDuplicates = 0;\n\
\tfor trialNumber = [trialsList]\n\
\t\tif trialNumber < 1 || trialNumber > signalSizes(1)\n\
\t\t\tcontinue;\n\
\t\tend\n\
\t\t% Markers of current trial sorted by time, markers without time removed\n\
\t\ttrialFirst = firstValues(firstValues(:, 1) == trialNumber, :);\n\
\t\ttrialFirst = trialFirst(~isnan(trialFirst(:, 2)), :);\n\
\t\t[~, order] = sort(trialFirst(:, 2));\n\
\t\ttrialFirst = trialFirst(order, :);\n\
\t\ttrialSecond = secondValues(secondValues(:, 1) == trialNumber, :);\n\
\t\ttrialSecond = trialSecond(~isnan(trialSecond(:, 2)), :);\n\
\t\t[~, order] = sort(trialSecond(:, 2));\n\
\t\ttrialSecond = trialSecond(order, :);\n\
\t\tkeepSecond = true(size(trialSecond, 1), 1);\n\
\t\tusedFirst = false(size(trialFirst, 1), 1);\n\
\t\t% Duplicate : a second group marker within the tolerance of an unused first group marker (the nearest one)\n\
\t\tfor secondIndex = 1:size(trialSecond, 1)\n\
\t\t\tcandidates = find((abs(trialFirst(:, 2) - trialSecond(secondIndex, 2)) <= tolerance) & ~usedFirst);\n\
\t\t\tif isempty(candidates)\n\
\t\t\t\tcontinue;\n\
\t\t\tend\n\
\t\t\tnbDuplicates = nbDuplicates + 1;\n\
\t\t\t[~, firstIndex] = min(abs(trialFirst(candidates, 2) - trialSecond(secondIndex, 2)));\n\
\t\t\tfirstIndex = candidates(firstIndex);\n\
\t\t\tusedFirst(firstIndex) = true;\n\
\t\t\tif strcmp('duplicatesMode', 'KeepBoth')\n\
\t\t\t\tcontinue;\n\
\t\t\tend\n\
\t\t\tkeepSecond(secondIndex) = false;\n\
\t\t\tif strcmp('duplicatesMode', 'Mean')\n\
\t\t\t\ttrialFirst(firstIndex, 2:3) = (trialFirst(firstIndex, 2:3) + trialSecond(secondIndex, 2:3)) / 2;\n\
\t\t\tend\n\
\t\tend\n\
\t\t% Merged markers sorted by time (stable sort) : first group markers come first at equal times\n\
\t\ttrialMerged = [trialFirst; trialSecond(keepSecond, :)];\n\
\t\t[~, order] = sort(trialMerged(:, 2));\n\
\t\tmergedValues = [mergedValues; trialMerged(order, :)];\n\
\tend\n\
\t% Create merged markers group\n\
\tinputSignal.MarkersGroup_mergedLabel_Values = mergedValues;\n\
\tinputSignal.MarkersGroupsLabels = [existingLabels, {'mergedLabel'}];\n\
\tinputSignal.NbMarkersGroups = nbMarkersGroups + 1;\n\
\tif nbDuplicates > 0\n\
\t\tmessage = [datestr(now, 'HH:MM:SS.FFF'), ' - From Merge Markers Groups function -> ', num2str(nbDuplicates), ' duplicates (tolerance ', num2str(tolerance), ' s, duplicatesMode) : mergedLabel (inputSignal)'];\n\
\t\tif exist('ErrorMessages')\n\
\t\t\tErrorMessages = [ErrorMessages, {message}];\n\
\t\telse\n\
\t\t\tErrorMessages = {message};\n\
\t\tend\n\
\tend\n\
\tif ~exist('createdOrModifiedChannels')\n\
\t\tcreatedOrModifiedChannels = {'inputSignal'};\n\
\telse\n\
\t\tcreatedOrModifiedChannels = [createdOrModifiedChannels; {'inputSignal'}];\n\
\tend\n\
else\n\
\tmessage = [datestr(now, 'HH:MM:SS.FFF'), ' - From Merge Markers Groups function -> A markers group with this label already exists : mergedLabel (inputSignal)'];\n\
\tif exist('ErrorMessages')\n\
\t\tErrorMessages = [ErrorMessages, {message}];\n\
\telse\n\
\t\tErrorMessages = {message};\n\
\tend\n\
end\n\
clear signalSizes nbMarkersGroups existingLabels firstValues secondValues tolerance mergedValues nbDuplicates trialNumber;\n\
clear trialFirst trialSecond order keepSecond usedFirst secondIndex candidates firstIndex trialMerged message;\n
