MENU_TITLE = Rebase
DESCRIPTION = Remove from each trial its mean computed over a time window (beginning, end, front cut, end cut or markers)
MENU_TITLE_FR = Rebase (retrait de la moyenne)
MENU_TITLE_PL = Rebase (usunięcie średniej)
DESCRIPTION_FR = Retire à chaque essai sa moyenne calculée sur une fenêtre temporelle (début, fin, avant coupe, après coupe ou marqueurs)
DESCRIPTION_PL = Odejmuje od każdej próby jej średnią obliczoną w oknie czasowym (początek, koniec, przycięcia lub znaczniki)

# Now start specific python function 
FUNCTION_CODE = # Rebase signal : for each trial, remove the mean computed over a time window\n\
import numpy;\n\
from datetime import datetime;\n\
inputValues = docometre.experiments['inputSignal.Values'];\n\
nbSamples = docometre.experiments['inputSignal.NbSamples'];\n\
sampleFrequency = float(docometre.experiments['inputSignal.SampleFrequency']);\n\
# Create rebased signal : trials that are not rebased are copied unchanged\n\
docometre.experiments['outputSignal.Values'] = numpy.array(inputValues, dtype = float, copy = True);\n\
docometre.experiments['outputSignal.NbSamples'] = numpy.copy(nbSamples);\n\
docometre.experiments['outputSignal.FrontCut'] = numpy.copy(docometre.experiments['inputSignal.FrontCut']);\n\
docometre.experiments['outputSignal.EndCut'] = numpy.copy(docometre.experiments['inputSignal.EndCut']);\n\
docometre.experiments['outputSignal.isSignal'] = 1;\n\
docometre.experiments['outputSignal.isCategory'] = 0;\n\
docometre.experiments['outputSignal.isEvent'] = 0;\n\
docometre.experiments['outputSignal.NbFeatures'] = 0;\n\
docometre.experiments['outputSignal.NbMarkersGroups'] = 0;\n\
docometre.experiments['outputSignal.SampleFrequency'] = numpy.copy(docometre.experiments['inputSignal.SampleFrequency']);\n\
outputValues = docometre.experiments['outputSignal.Values'];\n\
skippedTrials = [];\n\
for trialIndex in numpy.r_[trialsList]:\n\
	\tif trialIndex < 0 or trialIndex >= inputValues.shape[0]: continue;\n\
	\ttrialEnd = int(nbSamples[trialIndex]);\n\
	\t# Window bounds are 0-based sample indices : window is [bounds[0], bounds[1][\n\
	\tbounds = [];\n\
	\tfor boundName in ['fromMarker', 'toMarker']:\n\
		\t\tboundIndex = None;\n\
		\t\tif boundName == 'From_Beginning':\n\
			\t\t\tboundIndex = 0;\n\
		\t\telif boundName == 'To_End':\n\
			\t\t\tboundIndex = trialEnd;\n\
		\t\telif boundName.endswith('.FrontCut') or boundName.endswith('.EndCut'):\n\
			\t\t\t# Front or end cut may belong to another signal : convert it using its own sample frequency\n\
			\t\t\tboundSampleFrequency = float(docometre.experiments[boundName.rsplit('.', 1)[0] + '.SampleFrequency']);\n\
			\t\t\tboundIndex = int(round(float(docometre.experiments[boundName][trialIndex]) * sampleFrequency / boundSampleFrequency));\n\
		\t\telse:\n\
			\t\t\t# Markers group values : one row per marker [trial number, time, value]\n\
			\t\t\tmarkersValues = docometre.experiments[boundName + '_Values'];\n\
			\t\t\tmarkersRows = numpy.where(markersValues[:,0] == trialIndex + 1)[0];\n\
			\t\t\tif markersRows.size > 0: boundIndex = int(markersValues[markersRows[0], 1] * sampleFrequency);\n\
		\t\tbounds.append(boundIndex);\n\
	\tif bounds[0] is None or bounds[1] is None:\n\
		\t\tskippedTrials.append(str(trialIndex + 1));\n\
		\t\tcontinue;\n\
	\tfromIndex = min(max(bounds[0], 0), trialEnd);\n\
	\ttoIndex = min(max(bounds[1], 0), trialEnd);\n\
	\twindowValues = inputValues[trialIndex, fromIndex:toIndex];\n\
	\twindowValues = windowValues[~numpy.isnan(windowValues)];\n\
	\tif windowValues.size == 0:\n\
		\t\tskippedTrials.append(str(trialIndex + 1));\n\
		\t\tcontinue;\n\
	\t# Remove mean from the whole trial : samples beyond NbSamples remain unchanged\n\
	\toutputValues[trialIndex, 0:trialEnd] = inputValues[trialIndex, 0:trialEnd] - windowValues.mean();\n\
if len(skippedTrials) > 0:\n\
	\tmessage = datetime.now().strftime('%Y-%m-%d %H:%M:%S:%f')[:-3] + ' - From Rebase function -> Missing bound or empty window, trials not rebased (outputSignal) : ' + ','.join(skippedTrials);\n\
	\tif 'ErrorMessages' in docometre.experiments.keys():\n\
		\t\tdocometre.experiments['ErrorMessages'] = docometre.experiments['ErrorMessages'] + '|' + message;\n\
	\telse:\n\
		\t\tdocometre.experiments['ErrorMessages'] = message;\n\
if not('createdOrModifiedChannels' in docometre.experiments.keys()):\n\
	\tdocometre.experiments['createdOrModifiedChannels'] = 'outputSignal';\n\
else:\n\
	\tdocometre.experiments['createdOrModifiedChannels'] = docometre.experiments['createdOrModifiedChannels'] + ':outputSignal';\n\
