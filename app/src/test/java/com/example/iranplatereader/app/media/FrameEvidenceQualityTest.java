package com.example.iranplatereader.app.media;

import org.junit.Test;
import static org.junit.Assert.*;

/** Opaque procedural pixels only: no files, recognizer, or personal identifiers. */
public class FrameEvidenceQualityTest {
    @Test public void crispLowConfidenceRegionOutscoresFlatHighConfidenceRegion() {
        FrameEvidenceQuality.Score flat = FrameEvidenceQuality.calculate(
                16, 16, 4, 4, 12, 12, 0.99, (x, y) -> 128);
        FrameEvidenceQuality.Score crisp = FrameEvidenceQuality.calculate(
                16, 16, 4, 4, 12, 12, 0.55, (x, y) -> (x + y) % 2 == 0 ? 0 : 255);
        assertEquals(0.0, flat.laplacianVariance, 1e-12);
        assertEquals(1040400.0, crisp.laplacianVariance, 1e-6);
        assertTrue(crisp.total > flat.total);
        assertTrue(crisp.total >= 0.0 && crisp.total <= 1.0);
    }

    @Test public void areaAndConfidenceContributeSeparately() {
        FrameEvidenceQuality.Score small = FrameEvidenceQuality.calculate(
                16, 16, 4, 4, 12, 12, 0.5, (x, y) -> 100);
        FrameEvidenceQuality.Score large = FrameEvidenceQuality.calculate(
                16, 16, 0, 0, 16, 16, 0.5, (x, y) -> 100);
        FrameEvidenceQuality.Score confident = FrameEvidenceQuality.calculate(
                16, 16, 4, 4, 12, 12, 0.9, (x, y) -> 100);
        assertEquals(0.25, small.areaFraction, 1e-12);
        assertEquals(1.0, large.areaFraction, 1e-12);
        assertTrue(large.total > small.total);
        assertTrue(confident.total > small.total);
    }

    @Test public void clipsCoordinatesWithoutSamplingOutsideRegion() {
        FrameEvidenceQuality.Score clipped = FrameEvidenceQuality.calculate(
                20, 10, -5, -9, 8, 6, 2.0, (x, y) -> {
                    assertTrue(x >= 0 && x < 8 && y >= 0 && y < 6);
                    return 77;
                });
        assertEquals(0.24, clipped.areaFraction, 1e-12);
        assertEquals(1.0, clipped.confidence, 1e-12);
        assertEquals(24, clipped.sampleCount);
        assertEquals(0.0, clipped.laplacianVariance, 1e-12);
    }

    @Test public void samplingIsBoundedForLargeProceduralImage() {
        int[] reads = {0};
        FrameEvidenceQuality.Score large = FrameEvidenceQuality.calculate(
                8192, 8192, 0, 0, 8192, 8192, Double.NaN, (x, y) -> {
                    assertTrue(x >= 0 && x < 8192 && y >= 0 && y < 8192);
                    reads[0]++;
                    return (x + y) % 2 == 0 ? 0 : 255;
                });
        assertEquals(32 * 32, large.sampleCount);
        assertEquals(5 * large.sampleCount, reads[0]);
        assertEquals(0.0, large.confidence, 1e-12);
        assertTrue(Double.isFinite(large.total));
    }

    @Test public void emptyAndThinRegionsAreSafe() {
        FrameEvidenceQuality.Score empty = FrameEvidenceQuality.calculate(
                10, 10, 8, 1, 2, 3, 0.9, (x, y) -> {
                    fail("must not sample an empty region");
                    return 0;
                });
        FrameEvidenceQuality.Score thin = FrameEvidenceQuality.calculate(
                10, 10, 0, 0, 2, 10, -1.0, (x, y) -> {
                    fail("must not sample outside a thin region");
                    return 0;
                });
        assertEquals(0.0, empty.total, 1e-12);
        assertEquals(0, empty.sampleCount);
        assertEquals(0, thin.sampleCount);
        assertEquals(0.0, thin.sharpness, 1e-12);
        assertEquals(0.2, thin.areaFraction, 1e-12);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsEmptyImageDimensions() {
        FrameEvidenceQuality.calculate(0, 10, 0, 0, 0, 10, 0.5, (x, y) -> 0);
    }
}
