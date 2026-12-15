package fr.univamu.ism.docometre.chartxyz;

/**
 * Listener of the double clicks on the legend entries of a chart (see
 * {@link CurveChartRenderer#addLegendEntryListener}): it is called on a left
 * double click on the entry of a curve (its colored line or its name), for
 * example to let the user change the color of that curve (see
 * {@link AbstractGLChart#setCurveColorEditable}).
 *
 * The call takes place in the OpenGL rendering thread (SWT thread with
 * {@link GLToolkit#SWT}, animator thread with {@link GLToolkit#NEWT}), outside
 * any lock. To act on SWT widgets from the listener, use Display.asyncExec.
 *
 * @param <C> type of the curves of the chart
 */
@FunctionalInterface
public interface LegendEntryListener<C extends CurveData<C>> {

    /** @param curve curve of the legend entry that was double clicked */
    void legendEntryDoubleClicked(C curve);
}
