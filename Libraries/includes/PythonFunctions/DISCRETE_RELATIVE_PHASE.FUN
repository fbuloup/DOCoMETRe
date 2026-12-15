MENU_TITLE = Discrete relative phase
DESCRIPTION = Compute, cycle by cycle, the discrete relative phase (degrees) of markers B relative to reference markers A, and its circular mean and standard deviation for each trial
MENU_TITLE_FR = Phase relative discrète
MENU_TITLE_PL = Dyskretna faza względna
DESCRIPTION_FR = Calcule, cycle par cycle, la phase relative discrète (degrés) des marqueurs B par rapport aux marqueurs de référence A, ainsi que sa moyenne et son écart-type circulaires pour chaque essai
DESCRIPTION_PL = Oblicza, cykl po cyklu, dyskretną fazę względną (w stopniach) znaczników B względem znaczników odniesienia A oraz jej średnią i odchylenie standardowe kołowe dla każdej próby

# Now start specific python function 
FUNCTION_CODE = # Compute Discrete Relative Phase (DRP) of markers group B relative to reference markers group A\n\
import numpy;\n\
from datetime import datetime;\n\
signalSizes = docometre.experiments['inputSignal.Values'].shape; # signalSizes[0] : trials number - signalSizes[1] : samples number\n\
nbMarkersGroups = 0;\n\
if 'inputSignal.NbMarkersGroups' in docometre.experiments.keys():\n\
\tnbMarkersGroups = int(docometre.experiments['inputSignal.NbMarkersGroups']);\n\
nbFeatures = 0;\n\
if 'inputSignal.NbFeatures' in docometre.experiments.keys():\n\
\tnbFeatures = int(docometre.experiments['inputSignal.NbFeatures']);\n\
# Results must not overwrite an existing markers group or feature\n\
existingLabels = [];\n\
if nbMarkersGroups > 0:\n\
\texistingLabels = existingLabels + list(docometre.experiments['inputSignal.MarkersGroupsLabels']);\n\
if nbFeatures > 0:\n\
\texistingLabels = existingLabels + list(docometre.experiments['inputSignal.FeaturesLabels']);\n\
compute = True;\n\
for newLabel in ['drpLabel', 'drpLabel_Mean', 'drpLabel_SD', 'drpLabel_N']:\n\
\tif newLabel in existingLabels:\n\
\t\tcompute = False;\n\
if compute:\n\
\t# Markers groups values : one row per marker [trial number, time, value]\n\
\treferenceValues = numpy.reshape(docometre.experiments['referenceMarkers_Values'], (-1, 3));\n\
\totherValues = numpy.reshape(docometre.experiments['otherMarkers_Values'], (-1, 3));\n\
\t# One DRP marker per cycle : [trial number, time of reference event starting the cycle, phase in degrees]\n\
\tdrpMarkersValues = numpy.zeros((0, 3));\n\
\t# Circular statistics per trial : NaN for trials that are not computed\n\
\tdrpMean = numpy.full(signalSizes[0], numpy.nan);\n\
\tdrpSD = numpy.full(signalSizes[0], numpy.nan);\n\
\tdrpN = numpy.full(signalSizes[0], numpy.nan);\n\
\tskippedTrials = [];\n\
\tfor trialIndex in numpy.r_[trialsList]:\n\
\t\tif trialIndex < 0 or trialIndex >= signalSizes[0]: continue;\n\
\t\t# Events times of current trial, sorted, NaN removed\n\
\t\ttA = referenceValues[referenceValues[:, 0] == trialIndex + 1, 1];\n\
\t\ttA = numpy.sort(tA[~numpy.isnan(tA)]);\n\
\t\ttB = otherValues[otherValues[:, 0] == trialIndex + 1, 1];\n\
\t\ttB = numpy.sort(tB[~numpy.isnan(tB)]);\n\
\t\tusedB = numpy.zeros(tB.size, dtype = bool);\n\
\t\t# Raw phases, used for circular statistics (markers hold phases in the chosen convention)\n\
\t\tphases = [];\n\
\t\t# Cycle i goes from tA[i] to tA[i+1]\n\
\t\tfor cycleIndex in range(tA.size - 1):\n\
\t\t\tperiod = tA[cycleIndex + 1] - tA[cycleIndex];\n\
\t\t\tif period <= 0: continue;\n\
\t\t\tif 'drpConvention' == 'Centered':\n\
\t\t\t\t# Unused B events within half a period around tA[i] : the nearest one is matched, phase in [-180, 180[\n\
\t\t\t\tcandidates = numpy.where((tB >= tA[cycleIndex] - period / 2) & (tB < tA[cycleIndex] + period / 2) & ~usedB)[0];\n\
\t\t\t\tif candidates.size == 0: continue;\n\
\t\t\t\tnearest = candidates[numpy.argmin(numpy.abs(tB[candidates] - tA[cycleIndex]))];\n\
\t\t\telse:\n\
\t\t\t\t# Unused B events in the cycle [tA[i], tA[i+1][ : the first one is matched, phase in [0, 360[\n\
\t\t\t\tcandidates = numpy.where((tB >= tA[cycleIndex]) & (tB < tA[cycleIndex] + period) & ~usedB)[0];\n\
\t\t\t\tif candidates.size == 0: continue;\n\
\t\t\t\tnearest = candidates[0];\n\
\t\t\tusedB[nearest] = True;\n\
\t\t\tphase = 360.0 * (tB[nearest] - tA[cycleIndex]) / period;\n\
\t\t\tphases.append(phase);\n\
\t\t\t# Folded convention : phase in [0, 180], 0 for in-phase and 180 for anti-phase\n\
\t\t\tif 'drpConvention' == 'Folded' and phase > 180.0: phase = 360.0 - phase;\n\
\t\t\tdrpMarkersValues = numpy.append(drpMarkersValues, [[trialIndex + 1, tA[cycleIndex], phase]], axis = 0);\n\
\t\tdrpN[trialIndex] = len(phases);\n\
\t\tif len(phases) == 0:\n\
\t\t\tskippedTrials.append(str(trialIndex + 1));\n\
\t\t\tcontinue;\n\
\t\t# Circular mean (angle of the mean resultant vector) and circular standard deviation sqrt(-2 ln R), computed on raw phases\n\
\t\tmeanVector = numpy.mean(numpy.exp(1j * numpy.array(phases) * numpy.pi / 180.0));\n\
\t\tresultantLength = min(float(numpy.abs(meanVector)), 1.0);\n\
\t\tmeanPhase = float(numpy.angle(meanVector)) * 180.0 / numpy.pi;\n\
\t\t# Mean phase expressed in the chosen convention\n\
\t\tif 'drpConvention' == 'Centered':\n\
\t\t\tif meanPhase >= 180.0: meanPhase = meanPhase - 360.0;\n\
\t\telse:\n\
\t\t\tif meanPhase < 0: meanPhase = meanPhase + 360.0;\n\
\t\t\tif meanPhase >= 360.0: meanPhase = meanPhase - 360.0;\n\
\t\t\tif 'drpConvention' == 'Folded' and meanPhase > 180.0: meanPhase = 360.0 - meanPhase;\n\
\t\tdrpMean[trialIndex] = meanPhase;\n\
\t\tif resultantLength > 0: drpSD[trialIndex] = numpy.sqrt(abs(-2.0 * numpy.log(resultantLength))) * 180.0 / numpy.pi;\n\
\t\telse: drpSD[trialIndex] = numpy.inf;\n\
\t# Create DRP markers group\n\
\tdocometre.experiments['inputSignal.MarkersGroup_drpLabel_Values'] = drpMarkersValues;\n\
\tif nbMarkersGroups == 0:\n\
\t\tdocometre.experiments['inputSignal.MarkersGroupsLabels'] = ['drpLabel'];\n\
\telse:\n\
\t\tmarkersGroupsLabels = list(docometre.experiments['inputSignal.MarkersGroupsLabels']);\n\
\t\tmarkersGroupsLabels.append('drpLabel');\n\
\t\tdocometre.experiments['inputSignal.MarkersGroupsLabels'] = markersGroupsLabels;\n\
\tdocometre.experiments['inputSignal.NbMarkersGroups'] = nbMarkersGroups + 1;\n\
\t# Create DRP features : circular mean, circular standard deviation and number of cycles\n\
\tfeaturesLabels = [];\n\
\tif nbFeatures > 0:\n\
\t\tfeaturesLabels = list(docometre.experiments['inputSignal.FeaturesLabels']);\n\
\tfeaturesLabels.append('drpLabel_Mean');\n\
\tfeaturesLabels.append('drpLabel_SD');\n\
\tfeaturesLabels.append('drpLabel_N');\n\
\tdocometre.experiments['inputSignal.FeaturesLabels'] = featuresLabels;\n\
\tdocometre.experiments['inputSignal.NbFeatures'] = nbFeatures + 3;\n\
\tdocometre.experiments['inputSignal.Feature_drpLabel_Mean_Values'] = drpMean;\n\
\tdocometre.experiments['inputSignal.Feature_drpLabel_SD_Values'] = drpSD;\n\
\tdocometre.experiments['inputSignal.Feature_drpLabel_N_Values'] = drpN;\n\
\tif len(skippedTrials) > 0:\n\
\t\tmessage = datetime.now().strftime('%Y-%m-%d %H:%M:%S:%f')[:-3] + ' - From Discrete Relative Phase function -> No cycle found for trials (inputSignal) : ' + ','.join(skippedTrials);\n\
\t\tif 'ErrorMessages' in docometre.experiments.keys():\n\
\t\t\tdocometre.experiments['ErrorMessages'] = docometre.experiments['ErrorMessages'] + '|' + message;\n\
\t\telse:\n\
\t\t\tdocometre.experiments['ErrorMessages'] = message;\n\
\tif not('createdOrModifiedChannels' in docometre.experiments.keys()):\n\
\t\tdocometre.experiments['createdOrModifiedChannels'] = 'inputSignal';\n\
\telse:\n\
\t\tdocometre.experiments['createdOrModifiedChannels'] = docometre.experiments['createdOrModifiedChannels'] + ':inputSignal';\n\
else:\n\
\tmessage = datetime.now().strftime('%Y-%m-%d %H:%M:%S:%f')[:-3] + ' - From Discrete Relative Phase function -> A markers group or a feature with this label already exists : drpLabel (inputSignal)';\n\
\tif 'ErrorMessages' in docometre.experiments.keys():\n\
\t\tdocometre.experiments['ErrorMessages'] = docometre.experiments['ErrorMessages'] + '|' + message;\n\
\telse:\n\
\t\tdocometre.experiments['ErrorMessages'] = message;\n
