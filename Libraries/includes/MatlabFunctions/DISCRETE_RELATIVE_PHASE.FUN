MENU_TITLE = Discrete relative phase
DESCRIPTION = Compute, cycle by cycle, the discrete relative phase (degrees) of markers B relative to reference markers A, and its circular mean and standard deviation for each trial
MENU_TITLE_FR = Phase relative discrète
MENU_TITLE_PL = Dyskretna faza względna
DESCRIPTION_FR = Calcule, cycle par cycle, la phase relative discrète (degrés) des marqueurs B par rapport aux marqueurs de référence A, ainsi que sa moyenne et son écart-type circulaires pour chaque essai
DESCRIPTION_PL = Oblicza, cykl po cyklu, dyskretną fazę względną (w stopniach) znaczników B względem znaczników odniesienia A oraz jej średnią i odchylenie standardowe kołowe dla każdej próby

# Now start specific matlab function 
FUNCTION_CODE = % Compute Discrete Relative Phase (DRP) of markers group B relative to reference markers group A\n\
signalSizes = size(inputSignal.Values); % signalSizes(1) : trials number - signalSizes(2) : samples number\n\
nbMarkersGroups = 0;\n\
if isfield(inputSignal, 'NbMarkersGroups')\n\
\tnbMarkersGroups = double(inputSignal.NbMarkersGroups);\n\
end\n\
nbFeatures = 0;\n\
if isfield(inputSignal, 'NbFeatures')\n\
\tnbFeatures = double(inputSignal.NbFeatures);\n\
end\n\
% Results must not overwrite an existing markers group or feature\n\
existingLabels = {};\n\
if nbMarkersGroups > 0\n\
\texistingLabels = [existingLabels, reshape(cellstr(inputSignal.MarkersGroupsLabels), 1, [])];\n\
end\n\
if nbFeatures > 0\n\
\texistingLabels = [existingLabels, reshape(cellstr(inputSignal.FeaturesLabels), 1, [])];\n\
end\n\
if ~any(ismember({'drpLabel', 'drpLabel_Mean', 'drpLabel_SD', 'drpLabel_N'}, existingLabels))\n\
\t% Markers groups values : one row per marker [trial number, time, value]\n\
\treferenceValues = referenceMarkers_Values;\n\
\tif isempty(referenceValues)\n\
\t\treferenceValues = zeros(0, 3);\n\
\tend\n\
\totherValues = otherMarkers_Values;\n\
\tif isempty(otherValues)\n\
\t\totherValues = zeros(0, 3);\n\
\tend\n\
\t% One DRP marker per cycle : [trial number, time of reference event starting the cycle, phase in degrees]\n\
\tdrpMarkersValues = zeros(0, 3);\n\
\t% Circular statistics per trial : NaN for trials that are not computed\n\
\tdrpMean = NaN(signalSizes(1), 1);\n\
\tdrpSD = NaN(signalSizes(1), 1);\n\
\tdrpN = NaN(signalSizes(1), 1);\n\
\tskippedTrials = [];\n\
\tfor trialNumber = [trialsList]\n\
\t\tif trialNumber < 1 || trialNumber > signalSizes(1)\n\
\t\t\tcontinue;\n\
\t\tend\n\
\t\t% Events times of current trial, sorted, NaN removed\n\
\t\ttA = referenceValues(referenceValues(:, 1) == trialNumber, 2);\n\
\t\ttA = sort(tA(~isnan(tA)));\n\
\t\ttB = otherValues(otherValues(:, 1) == trialNumber, 2);\n\
\t\ttB = sort(tB(~isnan(tB)));\n\
\t\tusedB = false(size(tB));\n\
\t\t% Raw phases, used for circular statistics (markers hold phases in the chosen convention)\n\
\t\tphases = [];\n\
\t\t% Cycle i goes from tA(i) to tA(i+1)\n\
\t\tfor cycleIndex = 1:numel(tA) - 1\n\
\t\t\tperiod = tA(cycleIndex + 1) - tA(cycleIndex);\n\
\t\t\tif period <= 0\n\
\t\t\t\tcontinue;\n\
\t\t\tend\n\
\t\t\tif strcmp('drpConvention', 'Centered')\n\
\t\t\t\t% Unused B events within half a period around tA(i) : the nearest one is matched, phase in [-180, 180[\n\
\t\t\t\tcandidates = find((tB >= tA(cycleIndex) - period / 2) & (tB < tA(cycleIndex) + period / 2) & ~usedB);\n\
\t\t\t\tif isempty(candidates)\n\
\t\t\t\t\tcontinue;\n\
\t\t\t\tend\n\
\t\t\t\t[~, nearest] = min(abs(tB(candidates) - tA(cycleIndex)));\n\
\t\t\t\tnearest = candidates(nearest);\n\
\t\t\telse\n\
\t\t\t\t% Unused B events in the cycle [tA(i), tA(i+1)[ : the first one is matched, phase in [0, 360[\n\
\t\t\t\tcandidates = find((tB >= tA(cycleIndex)) & (tB < tA(cycleIndex) + period) & ~usedB);\n\
\t\t\t\tif isempty(candidates)\n\
\t\t\t\t\tcontinue;\n\
\t\t\t\tend\n\
\t\t\t\tnearest = candidates(1);\n\
\t\t\tend\n\
\t\t\tusedB(nearest) = true;\n\
\t\t\tphase = 360 * (tB(nearest) - tA(cycleIndex)) / period;\n\
\t\t\tphases = [phases; phase];\n\
\t\t\t% Folded convention : phase in [0, 180], 0 for in-phase and 180 for anti-phase\n\
\t\t\tif strcmp('drpConvention', 'Folded') && phase > 180\n\
\t\t\t\tphase = 360 - phase;\n\
\t\t\tend\n\
\t\t\tdrpMarkersValues = [drpMarkersValues; trialNumber, tA(cycleIndex), phase];\n\
\t\tend\n\
\t\tdrpN(trialNumber) = numel(phases);\n\
\t\tif isempty(phases)\n\
\t\t\tskippedTrials = [skippedTrials, trialNumber];\n\
\t\t\tcontinue;\n\
\t\tend\n\
\t\t% Circular mean (angle of the mean resultant vector) and circular standard deviation sqrt(-2 ln R), computed on raw phases\n\
\t\tmeanVector = mean(exp(1i * phases * pi / 180));\n\
\t\tresultantLength = min(abs(meanVector), 1);\n\
\t\tmeanPhase = angle(meanVector) * 180 / pi;\n\
\t\t% Mean phase expressed in the chosen convention\n\
\t\tif strcmp('drpConvention', 'Centered')\n\
\t\t\tif meanPhase >= 180\n\
\t\t\t\tmeanPhase = meanPhase - 360;\n\
\t\t\tend\n\
\t\telse\n\
\t\t\tif meanPhase < 0\n\
\t\t\t\tmeanPhase = meanPhase + 360;\n\
\t\t\tend\n\
\t\t\tif meanPhase >= 360\n\
\t\t\t\tmeanPhase = meanPhase - 360;\n\
\t\t\tend\n\
\t\t\tif strcmp('drpConvention', 'Folded') && meanPhase > 180\n\
\t\t\t\tmeanPhase = 360 - meanPhase;\n\
\t\t\tend\n\
\t\tend\n\
\t\tdrpMean(trialNumber) = meanPhase;\n\
\t\tif resultantLength > 0\n\
\t\t\tdrpSD(trialNumber) = sqrt(abs(-2 * log(resultantLength))) * 180 / pi;\n\
\t\telse\n\
\t\t\tdrpSD(trialNumber) = Inf;\n\
\t\tend\n\
\tend\n\
\t% Create DRP markers group\n\
\tinputSignal.MarkersGroup_drpLabel_Values = drpMarkersValues;\n\
\tif nbMarkersGroups == 0\n\
\t\tinputSignal.MarkersGroupsLabels = {'drpLabel'};\n\
\telse\n\
\t\tinputSignal.MarkersGroupsLabels = [reshape(cellstr(inputSignal.MarkersGroupsLabels), 1, []), {'drpLabel'}];\n\
\tend\n\
\tinputSignal.NbMarkersGroups = nbMarkersGroups + 1;\n\
\t% Create DRP features : circular mean, circular standard deviation and number of cycles\n\
\tif nbFeatures == 0\n\
\t\tinputSignal.FeaturesLabels = {'drpLabel_Mean', 'drpLabel_SD', 'drpLabel_N'};\n\
\telse\n\
\t\tinputSignal.FeaturesLabels = [reshape(cellstr(inputSignal.FeaturesLabels), 1, []), {'drpLabel_Mean', 'drpLabel_SD', 'drpLabel_N'}];\n\
\tend\n\
\tinputSignal.NbFeatures = nbFeatures + 3;\n\
\tinputSignal.Feature_drpLabel_Mean_Values = drpMean;\n\
\tinputSignal.Feature_drpLabel_SD_Values = drpSD;\n\
\tinputSignal.Feature_drpLabel_N_Values = drpN;\n\
\tif ~isempty(skippedTrials)\n\
\t\tmessage = [datestr(now, 'HH:MM:SS.FFF'), ' - From Discrete Relative Phase function -> No cycle found for trials (inputSignal) : ', strjoin(arrayfun(@num2str, skippedTrials, 'UniformOutput', false), ',')];\n\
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
\tmessage = [datestr(now, 'HH:MM:SS.FFF'), ' - From Discrete Relative Phase function -> A markers group or a feature with this label already exists : drpLabel (inputSignal)'];\n\
\tif exist('ErrorMessages')\n\
\t\tErrorMessages = [ErrorMessages, {message}];\n\
\telse\n\
\t\tErrorMessages = {message};\n\
\tend\n\
end\n\
clear signalSizes nbMarkersGroups nbFeatures existingLabels referenceValues otherValues drpMarkersValues drpMean drpSD drpN skippedTrials;\n\
clear trialNumber tA tB usedB phases cycleIndex period candidates nearest phase meanVector resultantLength meanPhase message;\n
