MENU_TITLE = Signal from markers
DESCRIPTION = Create a signal from a markers group : marker values are interpolated (constant, linear or quadratic) at the sample times of a reference signal
MENU_TITLE_FR = Signal à partir de marqueurs
MENU_TITLE_PL = Sygnał ze znaczników
DESCRIPTION_FR = Crée un signal à partir d'un groupe de marqueurs : les valeurs des marqueurs sont interpolées (constante, linéaire ou quadratique) aux instants d'échantillonnage d'un signal de référence
DESCRIPTION_PL = Tworzy sygnał z grupy znaczników : wartości znaczników są interpolowane (stała, liniowa lub kwadratowa) w chwilach próbkowania sygnału odniesienia

# Now start specific matlab function 
FUNCTION_CODE = % Create a signal from a markers group : marker values are interpolated at the sample times of the reference signal\n\
sampleFrequency = double(referenceSignal.SampleFrequency);\n\
nbSamples = double(referenceSignal.NbSamples(:));\n\
% Markers group values : one row per marker [trial number, time, value]\n\
markersValues = sourceMarkers_Values;\n\
if isempty(markersValues)\n\
\tmarkersValues = zeros(0, 3);\n\
end\n\
angular = strcmp('angularOption', 'true');\n\
anglePeriod = angularPeriod;\n\
% Trials that are not computed are NaN, padding samples beyond NbSamples stay at zero\n\
outputValues = zeros(size(referenceSignal.Values));\n\
for trialRow = 1:size(outputValues, 1)\n\
\toutputValues(trialRow, 1:nbSamples(trialRow)) = NaN;\n\
end\n\
nbDuplicates = 0;\n\
emptyTrials = [];\n\
for trialNumber = [trialsList]\n\
\tif trialNumber < 1 || trialNumber > size(outputValues, 1)\n\
\t\tcontinue;\n\
\tend\n\
\ttrialEnd = nbSamples(trialNumber);\n\
\t% Markers of current trial sorted by time (stable sort), markers with NaN time or value removed\n\
\ttrialMarkers = markersValues(markersValues(:, 1) == trialNumber, :);\n\
\ttrialMarkers = trialMarkers(~isnan(trialMarkers(:, 2)) & ~isnan(trialMarkers(:, 3)), :);\n\
\tif isempty(trialMarkers)\n\
\t\temptyTrials = [emptyTrials, trialNumber];\n\
\t\tcontinue;\n\
\tend\n\
\t[~, order] = sort(trialMarkers(:, 2));\n\
\ttrialMarkers = trialMarkers(order, :);\n\
\t% Markers at the same time : one value is kept (mean, first or last)\n\
\tmarkersTimes = [];\n\
\tmarkersAmplitudes = [];\n\
\tmarkerIndex = 1;\n\
\twhile markerIndex <= size(trialMarkers, 1)\n\
\t\tsameTime = find(trialMarkers(:, 2) == trialMarkers(markerIndex, 2));\n\
\t\tsameValues = trialMarkers(sameTime, 3);\n\
\t\tnbDuplicates = nbDuplicates + numel(sameTime) - 1;\n\
\t\tif strcmp('duplicatesMode', 'First')\n\
\t\t\tvalue = sameValues(1);\n\
\t\telseif strcmp('duplicatesMode', 'Last')\n\
\t\t\tvalue = sameValues(end);\n\
\t\telseif angular\n\
\t\t\t% Circular mean\n\
\t\t\tvalue = angle(mean(exp(2i * pi * sameValues / anglePeriod))) * anglePeriod / (2 * pi);\n\
\t\telse\n\
\t\t\tvalue = mean(sameValues);\n\
\t\tend\n\
\t\tmarkersTimes = [markersTimes; trialMarkers(markerIndex, 2)];\n\
\t\tmarkersAmplitudes = [markersAmplitudes; value];\n\
\t\tmarkerIndex = markerIndex + numel(sameTime);\n\
\tend\n\
\tif angular\n\
\t\t% Unwrap values : interpolation follows the shortest way between two consecutive angles\n\
\t\tsteps = diff(markersAmplitudes);\n\
\t\tsteps = steps - anglePeriod * floor(steps / anglePeriod + 0.5);\n\
\t\tmarkersAmplitudes = markersAmplitudes(1) + [0; cumsum(steps)];\n\
\tend\n\
\tsampleTimes = (0:trialEnd - 1)' / sampleFrequency;\n\
\tif numel(markersTimes) == 1\n\
\t\ttrialValues = markersAmplitudes(1) * ones(trialEnd, 1);\n\
\telseif strcmp('interpolationMode', 'Constant')\n\
\t\t% Value held until the next marker\n\
\t\tpreviousIndex = interp1(markersTimes, (1:numel(markersTimes))', sampleTimes, 'previous');\n\
\t\tpreviousIndex(sampleTimes < markersTimes(1)) = 1;\n\
\t\tpreviousIndex(sampleTimes >= markersTimes(end)) = numel(markersTimes);\n\
\t\ttrialValues = markersAmplitudes(previousIndex);\n\
\telseif strcmp('interpolationMode', 'Linear')\n\
\t\ttrialValues = interp1(markersTimes, markersAmplitudes, sampleTimes, 'linear');\n\
\telse\n\
\t\t% Piecewise cubic Hermite interpolation (PCHIP) : no overshoot between markers\n\
\t\ttrialValues = pchip(markersTimes, markersAmplitudes, sampleTimes);\n\
\tend\n\
\t% First and last values extended to the trial bounds\n\
\ttrialValues(sampleTimes < markersTimes(1)) = markersAmplitudes(1);\n\
\ttrialValues(sampleTimes > markersTimes(end)) = markersAmplitudes(end);\n\
\tif angular\n\
\t\t% Values wrapped into [0, period[ when all marker values are positive, into [-period/2, period/2[ otherwise\n\
\t\tlowBound = 0;\n\
\t\tif any(trialMarkers(:, 3) < 0)\n\
\t\t\tlowBound = -anglePeriod / 2;\n\
\t\tend\n\
\t\ttrialValues = mod(trialValues - lowBound, anglePeriod) + lowBound;\n\
\t\t% Rounding errors : values equal to the upper bound go to the lower bound\n\
\t\ttrialValues(trialValues > lowBound + anglePeriod * (1 - 1e-12)) = lowBound;\n\
\tend\n\
\toutputValues(trialNumber, 1:trialEnd) = trialValues;\n\
end\n\
% Create signal\n\
outputSignal.Values = outputValues;\n\
outputSignal.NbSamples = referenceSignal.NbSamples;\n\
outputSignal.isSignal = 1;\n\
outputSignal.isCategory = 0;\n\
outputSignal.isEvent = 0;\n\
outputSignal.NbMarkersGroups = 0;\n\
outputSignal.NbFeatures = 0;\n\
outputSignal.SampleFrequency = referenceSignal.SampleFrequency;\n\
outputSignal.FrontCut = referenceSignal.FrontCut;\n\
outputSignal.EndCut = referenceSignal.EndCut;\n\
messages = {};\n\
if nbDuplicates > 0\n\
\tmessages = [messages, {[datestr(now, 'HH:MM:SS.FFF'), ' - From Signal From Markers function -> ', num2str(nbDuplicates), ' markers at the same time as another one (duplicatesMode) : sourceMarkers']}];\n\
end\n\
if ~isempty(emptyTrials)\n\
\tmessages = [messages, {[datestr(now, 'HH:MM:SS.FFF'), ' - From Signal From Markers function -> No marker, trials set to NaN (outputSignal) : ', strjoin(arrayfun(@num2str, emptyTrials, 'UniformOutput', false), ',')]}];\n\
end\n\
if ~isempty(messages)\n\
\tif exist('ErrorMessages')\n\
\t\tErrorMessages = [ErrorMessages, messages];\n\
\telse\n\
\t\tErrorMessages = messages;\n\
\tend\n\
end\n\
if ~exist('createdOrModifiedChannels')\n\
\tcreatedOrModifiedChannels = {'outputSignal'};\n\
else\n\
\tcreatedOrModifiedChannels = [createdOrModifiedChannels; {'outputSignal'}];\n\
end\n\
clear sampleFrequency nbSamples markersValues angular anglePeriod outputValues trialRow nbDuplicates emptyTrials trialNumber trialEnd;\n\
clear trialMarkers order markersTimes markersAmplitudes markerIndex sameTime sameValues value steps sampleTimes trialValues previousIndex lowBound messages;\n
