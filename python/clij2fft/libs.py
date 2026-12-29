from ctypes import *
import numpy as np
import numpy.ctypeslib as npct
import os
import sys

def getlib():
    """
    
    returns the cdll that contains the clij2 functions and sets up the function argument types using ctypes

    the code is inspired by this example https://github.com/koschink/PyYacuDecu

    note the clij2fft library must be on the system path for the CDLL to be set up properly

    Returns:
        [cdll]: cdll containing clij2 functions
    """

    # here we load the clij2fft library.  The library is 
    # expected to be somewhere on the library path of the 
    # OS and application.   
    if os.name=='posix' and sys.platform!='darwin':
        clij2fft=CDLL('libclij2fft.so', mode=RTLD_GLOBAL)
    elif os.name=='posix' and sys.platform =='darwin':
        clij2fft=CDLL('libclij2fft.dylib', mode=RTLD_GLOBAL)
    # if not posix assume windows
    else:
        clij2fft=CDLL('clij2fft.dll', mode=RTLD_GLOBAL)
    
    array_3d_float = npct.ndpointer(dtype=np.float32, ndim=3 , flags='CONTIGUOUS')

    clij2fft.deconv3d_32f.argtypes = [c_int, c_int, c_int, c_int, array_3d_float, array_3d_float, array_3d_float, array_3d_float, c_int, c_int]
    clij2fft.deconv3d_32f_tv.argtypes = [c_int, c_float, c_int, c_int, c_int, array_3d_float, array_3d_float, array_3d_float, array_3d_float, c_int, c_int]
    clij2fft.convcorr3d_32f.argtypes = [c_int, c_int, c_int, array_3d_float, array_3d_float, array_3d_float, c_bool, c_int, c_int]

    # the same computations on GPU buffers in a context the caller made (as the Java side uses them):
    # sizes, buffers, then the context, queue and device as OpenCL handles
    clij2fft.conv3d_32f_lp.argtypes = [c_size_t, c_size_t, c_size_t, c_longlong, c_longlong, c_longlong, c_bool, c_longlong, c_longlong, c_longlong]
    clij2fft.deconv3d_32f_lp_tv.argtypes = [c_int, c_float, c_size_t, c_size_t, c_size_t, c_longlong, c_longlong, c_longlong, c_longlong, c_longlong, c_longlong, c_longlong]
    # the same with Biggs-Andrews acceleration (an int flag after the regularization factor); older native libraries lack it
    if hasattr(clij2fft, 'deconv3d_32f_lp_tv_accel'):
        clij2fft.deconv3d_32f_lp_tv_accel.argtypes = [c_int, c_float, c_int, c_size_t, c_size_t, c_size_t, c_longlong, c_longlong, c_longlong, c_longlong, c_longlong, c_longlong, c_longlong]

    return clij2fft


