package com.upmixtrainer.training

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Radix-2 Fourier transform in place. */
internal fun transform(re: DoubleArray, im: DoubleArray) {
    val n = re.size
    var j = 0
    for (i in 1 until n) {
        var bit = n shr 1
        while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
        j = j or bit
        if (i < j) {
            re[i] = re[j].also { re[j] = re[i] }
            im[i] = im[j].also { im[j] = im[i] }
        }
    }
    var size = 2
    while (size <= n) {
        val half = size / 2
        for (k in 0 until half) {
            val wr = cos(-2 * PI * k / size)
            val wi = sin(-2 * PI * k / size)
            for (a in k until n step size) {
                val b = a + half
                val xr = re[b] * wr - im[b] * wi
                val xi = re[b] * wi + im[b] * wr
                re[b] = re[a] - xr
                im[b] = im[a] - xi
                re[a] += xr
                im[a] += xi
            }
        }
        size *= 2
    }
}
