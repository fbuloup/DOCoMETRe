MENU_TITLE = Signal from markers
DESCRIPTION = Create a signal from a markers group : marker values are interpolated (constant, linear or quadratic) at the sample times of a reference signal
MENU_TITLE_FR = Signal à partir de marqueurs
MENU_TITLE_PL = Sygnał ze znaczników
DESCRIPTION_FR = Crée un signal à partir d'un groupe de marqueurs : les valeurs des marqueurs sont interpolées (constante, linéaire ou quadratique) aux instants d'échantillonnage d'un signal de référence
DESCRIPTION_PL = Tworzy sygnał z grupy znaczników : wartości znaczników są interpolowane (stała, liniowa lub kwadratowa) w chwilach próbkowania sygnału odniesienia

# Now start specific python function 
FUNCTION_CODE = # Create a signal from a markers group : marker values are interpolated at the sample times of the reference signal\n\
import numpy;\n\
import scipy.interpolate;\n\
from datetime import datetime;\n\
referenceValues = docometre.experiments['referenceSignal.Values'];\n\
sampleFrequency = float(docometre.experiments['referenceSignal.SampleFrequency']);\n\
nbSamples = docometre.experiments['referenceSignal.NbSamples'];\n\
# Markers group values : one row per marker [trial number, time, value]\n\
markersValues = numpy.reshape(docometre.experiments['sourceMarkers_Values'], (-1, 3));\n\
angular = 'angularOption' == 'true';\n\
anglePeriod = float(angularPeriod);\n\
# Trials that are not computed are NaN, padding samples beyond NbSamples stay at zero\n\
outputValues = numpy.zeros(referenceValues.shape);\n\
for trialRow in range(outputValues.shape[0]):\n\
\toutputValues[trialRow, 0:int(nbSamples[trialRow])] = numpy.nan;\n\
nbDuplicates = 0;\n\
emptyTrials = [];\n\
for trialIndex in numpy.r_[trialsList]:\n\
\tif trialIndex < 0 or trialIndex >= outputValues.shape[0]: continue;\n\
\ttrialEnd = int(nbSamples[trialIndex]);\n\
\t# Markers of current trial sorted by time, markers with NaN time or value removed\n\
\ttrialMarkers = markersValues[markersValues[:, 0] == trialIndex + 1];\n\
\ttrialMarkers = trialMarkers[~numpy.isnan(trialMarkers[:, 1]) & ~numpy.isnan(trialMarkers[:, 2])];\n\
\tif trialMarkers.shape[0] == 0:\n\
\t\temptyTrials.append(str(trialIndex + 1));\n\
\t\tcontinue;\n\
\ttrialMarkers = trialMarkers[numpy.argsort(trialMarkers[:, 1], kind = 'stable')];\n\
\t# Markers at the same time : one value is kept (mean, first or last)\n\
\tmarkersTimes = [];\n\
\tmarkersAmplitudes = [];\n\
\tmarkerIndex = 0;\n\
\twhile markerIndex < trialMarkers.shape[0]:\n\
\t\tsameTime = numpy.where(trialMarkers[:, 1] == trialMarkers[markerIndex, 1])[0];\n\
\t\tsameValues = trialMarkers[sameTime, 2];\n\
\t\tnbDuplicates = nbDuplicates + sameTime.size - 1;\n\
\t\tif 'duplicatesMode' == 'First':\n\
\t\t\tvalue = sameValues[0];\n\
\t\telif 'duplicatesMode' == 'Last':\n\
\t\t\tvalue = sameValues[-1];\n\
\t\telif angular:\n\
\t\t\t# Circular mean\n\
\t\t\tvalue = numpy.angle(numpy.mean(numpy.exp(2j * numpy.pi * sameValues / anglePeriod))) * anglePeriod / (2 * numpy.pi);\n\
\t\telse:\n\
\t\t\tvalue = numpy.mean(sameValues);\n\
\t\tmarkersTimes.append(trialMarkers[markerIndex, 1]);\n\
\t\tmarkersAmplitudes.append(value);\n\
\t\tmarkerIndex = markerIndex + sameTime.size;\n\
\tmarkersTimes = numpy.array(markersTimes, dtype = float);\n\
\tmarkersAmplitudes = numpy.array(markersAmplitudes, dtype = float);\n\
\tif angular:\n\
\t\t# Unwrap values : interpolation follows the shortest way between two consecutive angles\n\
\t\tsteps = numpy.diff(markersAmplitudes);\n\
\t\tsteps = steps - anglePeriod * numpy.floor(steps / anglePeriod + 0.5);\n\
\t\tmarkersAmplitudes = markersAmplitudes[0] + numpy.concatenate([[0.0], numpy.cumsum(steps)]);\n\
\tsampleTimes = numpy.arange(trialEnd) / sampleFrequency;\n\
\tif markersTimes.size == 1:\n\
\t\ttrialValues = numpy.full(trialEnd, markersAmplitudes[0]);\n\
\telif 'interpolationMode' == 'Constant':\n\
\t\t# Value held until the next marker\n\
\t\ttrialValues = markersAmplitudes[numpy.maximum(numpy.searchsorted(markersTimes, sampleTimes, side = 'right') - 1, 0)];\n\
\telif 'interpolationMode' == 'Linear':\n\
\t\ttrialValues = numpy.interp(sampleTimes, markersTimes, markersAmplitudes);\n\
\telse:\n\
\t\t# Piecewise cubic Hermite interpolation (PCHIP) : no overshoot between markers\n\
\t\ttrialValues = scipy.interpolate.PchipInterpolator(markersTimes, markersAmplitudes, extrapolate = False)(sampleTimes);\n\
\t# First and last values extended to the trial bounds\n\
\ttrialValues[sampleTimes < markersTimes[0]] = markersAmplitudes[0];\n\
\ttrialValues[sampleTimes > markersTimes[-1]] = markersAmplitudes[-1];\n\
\tif angular:\n\
\t\t# Values wrapped into [0, period[ when all marker values are positive, into [-period/2, period/2[ otherwise\n\
\t\tlowBound = 0.0;\n\
\t\tif numpy.any(trialMarkers[:, 2] < 0): lowBound = -anglePeriod / 2;\n\
\t\ttrialValues = numpy.mod(trialValues - lowBound, anglePeriod) + lowBound;\n\
\t\t# Rounding errors : values equal to the upper bound go to the lower bound\n\
\t\ttrialValues[trialValues > lowBound + anglePeriod * (1 - 1e-12)] = lowBound;\n\
\toutputValues[trialIndex, 0:trialEnd] = trialValues;\n\
# Create signal\n\
docometre.experiments['outputSignal.Values'] = outputValues;\n\
docometre.experiments['outputSignal.NbSamples'] = numpy.copy(nbSamples);\n\
docometre.experiments['outputSignal.FrontCut'] = numpy.copy(docometre.experiments['referenceSignal.FrontCut']);\n\
docometre.experiments['outputSignal.EndCut'] = numpy.copy(docometre.experiments['referenceSignal.EndCut']);\n\
docometre.experiments['outputSignal.isSignal'] = 1;\n\
docometre.experiments['outputSignal.isCategory'] = 0;\n\
docometre.experiments['outputSignal.isEvent'] = 0;\n\
docometre.experiments['outputSignal.NbFeatures'] = 0;\n\
docometre.experiments['outputSignal.NbMarkersGroups'] = 0;\n\
docometre.experiments['outputSignal.SampleFrequency'] = numpy.copy(docometre.experiments['referenceSignal.SampleFrequency']);\n\
messages = [];\n\
if nbDuplicates > 0:\n\
\tmessages.append(datetime.now().strftime('%Y-%m-%d %H:%M:%S:%f')[:-3] + ' - From Signal From Markers function -> ' + str(nbDuplicates) + ' markers at the same time as another one (duplicatesMode) : sourceMarkers');\n\
if len(emptyTrials) > 0:\n\
\tmessages.append(datetime.now().strftime('%Y-%m-%d %H:%M:%S:%f')[:-3] + ' - From Signal From Markers function -> No marker, trials set to NaN (outputSignal) : ' + ','.join(emptyTrials));\n\
for message in messages:\n\
\tif 'ErrorMessages' in docometre.experiments.keys():\n\
\t\tdocometre.experiments['ErrorMessages'] = docometre.experiments['ErrorMessages'] + '|' + message;\n\
\telse:\n\
\t\tdocometre.experiments['ErrorMessages'] = message;\n\
if not('createdOrModifiedChannels' in docometre.experiments.keys()):\n\
\tdocometre.experiments['createdOrModifiedChannels'] = 'outputSignal';\n\
else:\n\
\tdocometre.experiments['createdOrModifiedChannels'] = docometre.experiments['createdOrModifiedChannels'] + ':outputSignal';\n
