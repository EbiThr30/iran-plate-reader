package com.example.iranplatereader.app.media;

/**
 * Generic quality score for an explicitly selected rectangular image region.
 * This class has no recognizer, identifier, time, tracking or persistence logic.
 * The weights are an engineering starting point, not measured accuracy.
 */
final class FrameEvidenceQuality {
    private static final Config DEFAULT = new Config(0.60, 0.20, 0.20, 256.0, 32);

    private static final class Config {
        final double sharpnessWeight;
        final double areaWeight;
        final double confidenceWeight;
        final double varianceScale;
        final int samplesPerAxis;

        Config(double sharpnessWeight, double areaWeight, double confidenceWeight,
               double varianceScale, int samplesPerAxis) {
            this.sharpnessWeight = sharpnessWeight;
            this.areaWeight = areaWeight;
            this.confidenceWeight = confidenceWeight;
            this.varianceScale = varianceScale;
            this.samplesPerAxis = samplesPerAxis;
        }
    }

    @FunctionalInterface
    interface Luminance {
        int at(int x, int y);
    }

    static final class Score {
        final double laplacianVariance;
        final double sharpness;
        final double areaFraction;
        final double confidence;
        final double total;
        final int sampleCount;

        private Score(double laplacianVariance, double sharpness, double areaFraction,
                      double confidence, double total, int sampleCount) {
            this.laplacianVariance = laplacianVariance;
            this.sharpness = sharpness;
            this.areaFraction = areaFraction;
            this.confidence = confidence;
            this.total = total;
            this.sampleCount = sampleCount;
        }
    }

    /**
     * Coordinates are half-open [left,right) x [top,bottom) and may be clipped.
     * Luminance values must be in [0,255]. Sample only pixel centers with all
     * neighbors inside the region; use bounded work without allocating a raster.
     * An empty/reversed rectangle is not evidence and receives a zero score.
     */
    static Score calculate(int imageWidth, int imageHeight, int left, int top,
                           int right, int bottom, double confidence, Luminance luminance) {
        if (imageWidth <= 0 || imageHeight <= 0) {
            throw new IllegalArgumentException("Invalid image dimensions");
        }
        left = clip(left, imageWidth);
        right = clip(right, imageWidth);
        top = clip(top, imageHeight);
        bottom = clip(bottom, imageHeight);
        if (left >= right || top >= bottom) {
            return new Score(0, 0, 0, 0, 0, 0);
        }

        final int width = right - left;
        final int height = bottom - top;
        final double area = ((double) width / imageWidth) * ((double) height / imageHeight);
        final int nx = Math.min(DEFAULT.samplesPerAxis, Math.max(0, width - 2));
        final int ny = Math.min(DEFAULT.samplesPerAxis, Math.max(0, height - 2));
        double mean = 0;
        double m2 = 0;
        int n = 0;
        // Uniform, integer-stride centers with Welford variance. Each sample
        // uses adjacent pixels, so a larger image does not change the kernel.
        for (int j = 0; j < ny; j++) {
            final int y = top + sampleCenter(j, ny, height - 2);
            for (int i = 0; i < nx; i++) {
                final int x = left + sampleCenter(i, nx, width - 2);
                final double d = 4.0 * luminance.at(x, y)
                        - luminance.at(x - 1, y) - luminance.at(x + 1, y)
                        - luminance.at(x, y - 1) - luminance.at(x, y + 1);
                n++;
                final double delta = d - mean;
                mean += delta / n;
                m2 += delta * (d - mean);
            }
        }
        final double variance = n == 0 ? 0 : Math.max(0.0, m2 / n);
        final double normalized = variance / (variance + DEFAULT.varianceScale);
        final double boundedConfidence = Double.isFinite(confidence)
                ? Math.max(0.0, Math.min(1.0, confidence)) : 0.0;
        final double total = DEFAULT.sharpnessWeight * normalized
                + DEFAULT.areaWeight * area
                + DEFAULT.confidenceWeight * boundedConfidence;
        return new Score(variance, normalized, area, boundedConfidence, total, n);
    }

    private static int sampleCenter(int index, int count, int interiorSize) {
        // Long arithmetic guards overflow at synthetic/extreme dimensions;
        // all returned coordinates are within the one-pixel interior.
        return 1 + (int) (((2L * index + 1) * interiorSize) / (2L * count));
    }

    private static int clip(int coordinate, int limit) {
        return Math.max(0, Math.min(coordinate, limit));
    }

    private FrameEvidenceQuality() {}
}
