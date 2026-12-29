"""Biggs-Andrews accelerated Richardson-Lucy on the GPU matches a numpy reference of the same loop.

The reference is the core of tnia-python's tnia/deconvolution/rlva.py (after J. Manton's rlgc),
started from the image as richardson_lucy does. Synthetic data only (small 3D bars).
"""
import numpy as np

from clij2fft.pad import get_next_fft_size
from clij2fft.richardson_lucy import richardson_lucy

ITERATIONS = 20


def _bars_problem(seed=0, shape=(32, 64, 64)):
    """ a few bright bars, blurred by a Gaussian PSF (longer in z), with Poisson noise """
    truth = np.zeros(shape, dtype=np.float32)
    for y in range(8, shape[1] - 8, 10):
        truth[10:22, y:y + 3, 12:52] = 100
    g = np.meshgrid(*[np.arange(s) - s // 2 for s in shape], indexing='ij')
    psf = np.exp(-(g[0] ** 2 / (2 * 3.0 ** 2) + g[1] ** 2 / (2 * 1.5 ** 2) + g[2] ** 2 / (2 * 1.5 ** 2)))
    psf = (psf / psf.sum()).astype(np.float32)
    otf = np.fft.rfftn(np.fft.ifftshift(psf))
    blurred = np.fft.irfftn(np.fft.rfftn(truth) * otf, s=shape, axes=(0, 1, 2))
    image = np.random.default_rng(seed).poisson(np.maximum(blurred, 0) + 1).astype(np.float32)
    return image, psf


def _reference(image, psf, iterations):
    """ Richardson-Lucy with Biggs-Andrews acceleration in numpy, starting from the image """
    otf = np.fft.rfftn(np.fft.ifftshift(psf))
    conv = lambda x, H: np.fft.irfftn(np.fft.rfftn(x) * H, s=image.shape, axes=tuple(range(image.ndim))).astype(np.float32)
    x = image.copy()
    x_prev = x
    g1 = g2 = np.zeros_like(x)
    for i in range(iterations):
        alpha = 0.0
        if i >= 2 and np.sum(g2 * g2) > 0:
            alpha = float(np.clip(np.sum(g1 * g2, dtype=np.float64) / np.sum(g2 * g2, dtype=np.float64), 0, 1))
        y = x + alpha * (x - x_prev)
        reblurred = conv(y, otf)
        ratio = np.where(reblurred > 0, image / np.where(reblurred > 0, reblurred, 1), 0).astype(np.float32)
        x_prev = x
        x = np.maximum(y * conv(ratio, np.conjugate(otf)), 0)
        g2, g1 = g1, x - y
    return x


def test_accelerated_rl_matches_reference():
    image, psf = _bars_problem()
    assert list(get_next_fft_size(list(image.shape))) == list(image.shape)  # no padding, so the two agree exactly

    gpu = richardson_lucy(image, psf, ITERATIONS, accelerate=True)
    reference = _reference(image, psf, ITERATIONS)

    np.testing.assert_allclose(gpu, reference, rtol=1e-3, atol=1e-3 * reference.max())
