/*-
 * #%L
 * Mars kymograph builder.
 * %%
 * Copyright (C) 2023 - 2026 Karl Duderstadt
 * %%
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 * 
 * 1. Redistributions of source code must retain the above copyright notice,
 *    this list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 * 
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 * #L%
 */

package de.mpg.biochem.mars.kymograph;

import net.imglib2.RandomAccess;
import net.imglib2.RandomAccessible;
import net.imglib2.RealInterval;
import net.imglib2.RealPoint;
import net.imglib2.RealRandomAccess;
import net.imglib2.interpolation.InterpolatorFactory;
import net.imglib2.type.numeric.RealType;

/**
 * Bicubic (Catmull-Rom) interpolation of 2D images, using the 4 x 4 nearest
 * pixels. The result passes through the pixel values and is clamped to the
 * range of the type, since it can overshoot at sharp edges. This is the same
 * interpolation as in the image viewer of mars-fx.
 *
 * @param <T> The pixel type
 */
class BicubicInterpolatorFactory<T extends RealType<T>> implements InterpolatorFactory<T, RandomAccessible<T>> {

    @Override
    public RealRandomAccess<T> create(RandomAccessible<T> source) {
        return new BicubicInterpolator<>(source.randomAccess());
    }

    @Override
    public RealRandomAccess<T> create(RandomAccessible<T> source, RealInterval interval) {
        return create(source);
    }

    private static final class BicubicInterpolator<T extends RealType<T>> extends RealPoint implements RealRandomAccess<T> {

        private final RandomAccess<T> pixel;
        private final T result;
        private final double[] wx = new double[4];
        private final double[] wy = new double[4];

        BicubicInterpolator(RandomAccess<T> pixel) {
            super(2);
            this.pixel = pixel;
            result = pixel.get().createVariable();
        }

        @Override
        public T get() {
            long x0 = (long) Math.floor(position[0]);
            long y0 = (long) Math.floor(position[1]);
            weights(position[0] - x0, wx);
            weights(position[1] - y0, wy);

            double sum = 0;
            for (int y = 0; y < 4; y++) {
                pixel.setPosition(x0 - 1, 0);
                pixel.setPosition(y0 - 1 + y, 1);
                double row = 0;
                for (int x = 0; x < 4; x++) {
                    row += wx[x] * pixel.get().getRealDouble();
                    pixel.fwd(0);
                }
                sum += wy[y] * row;
            }
            result.setReal(Math.max(result.getMinValue(), Math.min(result.getMaxValue(), sum)));
            return result;
        }

        /** Catmull-Rom weights of the pixels at -1, 0, 1 and 2. */
        private static void weights(double t, double[] w) {
            double t2 = t * t;
            double t3 = t2 * t;
            w[0] = -0.5 * t3 + t2 - 0.5 * t;
            w[1] = 1.5 * t3 - 2.5 * t2 + 1;
            w[2] = -1.5 * t3 + 2 * t2 + 0.5 * t;
            w[3] = 0.5 * t3 - 0.5 * t2;
        }

        @Override
        public RealRandomAccess<T> copy() {
            BicubicInterpolator<T> copy = new BicubicInterpolator<>(pixel.copy());
            copy.setPosition(this);
            return copy;
        }
    }
}
