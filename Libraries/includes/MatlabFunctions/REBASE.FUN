MENU_TITLE = Rebase
DESCRIPTION = Remove from each trial its mean computed over a time window (beginning, end, front cut, end cut or markers)
MENU_TITLE_FR = Rebase (retrait de la moyenne)
MENU_TITLE_PL = Rebase (usunięcie średniej)
DESCRIPTION_FR = Retire à chaque essai sa moyenne calculée sur une fenêtre temporelle (début, fin, avant coupe, après coupe ou marqueurs)
DESCRIPTION_PL = Odejmuje od każdej próby jej średnią obliczoną w oknie czasowym (początek, koniec, przycięcia lub znaczniki)

# Now start specific matlab function 
FUNCTION_CODE = % Rebase signal : for each trial, remove the mean computed over a time window\n\
nbTrials = size(inputSignal.Values, 1);\n\
% Create rebased signal : trials that are not rebased are copied unchanged\n\
outputSignal.Values = inputSignal.Values;\n\
outputSignal.NbSamples = inputSignal.NbSamples;\n\
outputSignal.isSignal = 1;\n\
outputSignal.isCategory = 0;\n\
outputSignal.isEvent = 0;\n\
outputSignal.NbMarkersGroups = 0;\n\
outputSignal.NbFeatures = 0;\n\
outputSignal.SampleFrequency = inputSignal.SampleFrequency;\n\
outputSignal.FrontCut = inputSignal.FrontCut;\n\
outputSignal.EndCut = inputSignal.EndCut;\n\
% Window bounds as 0-based sample indices (NaN when missing) : window is samples bound1+1 to bound2 (1-based)\n\
rebaseBounds = NaN(nbTrials, 2);\n\
rebaseBoundsNames = {'fromMarker', 'toMarker'};\n\
for boundNumber = 1:2\n\
	\tboundName = rebaseBoundsNames{boundNumber};\n\
	\tif strcmp(boundName, 'From_Beginning')\n\
		\t\trebaseBounds(:, boundNumber) = 0;\n\
	\telseif strcmp(boundName, 'To_End')\n\
		\t\trebaseBounds(:, boundNumber) = inputSignal.NbSamples(:);\n\
	\telseif ~isempty(regexp(boundName, '[.](FrontCut|EndCut)$', 'once'))\n\
		\t\t% Front or end cut may belong to another signal : convert it using its own sample frequency\n\
		\t\tboundValues = eval(boundName);\n\
		\t\tboundSampleFrequency = eval([regexprep(boundName, '[.](FrontCut|EndCut)$', ''), '.SampleFrequency']);\n\
		\t\trebaseBounds(:, boundNumber) = round(double(boundValues(:)) * inputSignal.SampleFrequency / boundSampleFrequency);\n\
	\telse\n\
		\t\t% Markers group values : one row per marker [trial number, time, value]\n\
		\t\tmarkersValues = eval([boundName, '_Values']);\n\
		\t\tfor trialNumber = 1:nbTrials\n\
			\t\t\tmarkersRows = find(markersValues(:,1) == trialNumber);\n\
			\t\t\tif ~isempty(markersRows)\n\
				\t\t\t\trebaseBounds(trialNumber, boundNumber) = floor(markersValues(markersRows(1), 2) * inputSignal.SampleFrequency);\n\
			\t\t\tend\n\
		\t\tend\n\
	\tend\n\
end\n\
skippedTrials = [];\n\
for trialNumber = [trialsList]\n\
	\tif trialNumber < 1 || trialNumber > nbTrials\n\
		\t\tcontinue;\n\
	\tend\n\
	\ttrialEnd = inputSignal.NbSamples(trialNumber);\n\
	\tif any(isnan(rebaseBounds(trialNumber, :)))\n\
		\t\tskippedTrials = [skippedTrials, trialNumber];\n\
		\t\tcontinue;\n\
	\tend\n\
	\tfromIndex = min(max(rebaseBounds(trialNumber, 1), 0), trialEnd);\n\
	\ttoIndex = min(max(rebaseBounds(trialNumber, 2), 0), trialEnd);\n\
	\twindowValues = inputSignal.Values(trialNumber, fromIndex+1:toIndex);\n\
	\twindowValues = windowValues(~isnan(windowValues));\n\
	\tif isempty(windowValues)\n\
		\t\tskippedTrials = [skippedTrials, trialNumber];\n\
		\t\tcontinue;\n\
	\tend\n\
	\t% Remove mean from the whole trial : samples beyond NbSamples remain unchanged\n\
	\toutputSignal.Values(trialNumber, 1:trialEnd) = inputSignal.Values(trialNumber, 1:trialEnd) - mean(windowValues);\n\
end\n\
if ~isempty(skippedTrials)\n\
	\tskippedTrialsText = sprintf('%d,', skippedTrials);\n\
	\trebaseMessage = [datestr(now,'HH:MM:SS.FFF'), ' - From Rebase function -> Missing bound or empty window, trials not rebased (outputSignal) : ', skippedTrialsText(1:end-1)];\n\
	\tif(exist('ErrorMessages'))\n\
		\t\tErrorMessages = [ErrorMessages, {rebaseMessage}];\n\
	\telse\n\
		\t\tErrorMessages = {rebaseMessage};\n\
	\tend\n\
end\n\
if (~exist('createdOrModifiedChannels'))\n\
	\tcreatedOrModifiedChannels = {'outputSignal'};\n\
else\n\
	\tcreatedOrModifiedChannels = [createdOrModifiedChannels; {'outputSignal'}];\n\
end\n\
clear nbTrials rebaseBounds rebaseBoundsNames boundNumber boundName boundValues boundSampleFrequency markersValues markersRows trialNumber trialEnd fromIndex toIndex windowValues skippedTrials skippedTrialsText rebaseMessage;\n\
