package com.superl3.s3keyboard;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class XrPanelGeometryTest {
    @Test public void widthAllowsIndependentResizeWithMinimumTargetSize() {
        assertEquals(720, XrPanelGeometry.widthPx(72, 1000, 1f));
        assertEquals(220, XrPanelGeometry.widthPx(25, 500, 1f));
        assertEquals(180, XrPanelGeometry.widthPx(25, 180, 1f));
        assertEquals(1000, XrPanelGeometry.widthPx(120, 1000, 1f));
    }

    @Test public void heightReservesGripAndClampsToWindow() {
        assertEquals(300, XrPanelGeometry.heightPx(300, 800, 32, 1f));
        assertEquals(168, XrPanelGeometry.heightPx(430, 200, 32, 1f));
        assertEquals(0, XrPanelGeometry.heightPx(300, 20, 32, 1f));
    }

    @Test public void positionRemainsInsideViewportAndSurvivesResize() {
        assertEquals(140, XrPanelGeometry.offset(500, 1000, 720));
        assertEquals(280, XrPanelGeometry.offset(1500, 1000, 720));
        assertEquals(0, XrPanelGeometry.offset(-10, 1000, 720));
        assertEquals(500, XrPanelGeometry.fraction(140, 1000, 720, 0));
        assertEquals(1000, XrPanelGeometry.fraction(900, 1000, 720, 0));
        assertEquals(700, XrPanelGeometry.fraction(0, 200, 200, 700));
    }

    @Test public void resizePersistsWidthPercentAndHeightDp() {
        assertEquals(58, XrPanelGeometry.percentForWidth(580, 1000));
        assertEquals(240, XrPanelGeometry.dpForHeight(480, 2f));
        assertEquals(430, XrPanelGeometry.dpForHeight(900, 1f));
    }
}
