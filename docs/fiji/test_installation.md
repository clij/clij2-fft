## Test the CLIJ 3D Deconvolution GUI in Fiji

This page covers installing and a first test. The options are described on the [CLIJ 3D Deconvolution GUI](deconvolution-gui.md) page.

### Add the update sites

Add the following update sites (`Help > Update...`, then `Manage Update Sites`):
* clijx-deconvolution
* clij2
* clij

To build from source instead, see the [build instructions](../buildlibs/build.md).

### Get bars test image

The bars test image can be found [here](https://www.dropbox.com/scl/fo/49jvlu3cpay647m1z84t1/AO3JePK-TP7rrz1KcYm_rVA?rlkey=jhsm89ififo518f7foovdh4e5&st=g4xkwpj1&dl=0)

###  Open CLIJ 3D Deconvolution Plugin

Choose ```Plugins > CLIJ > Deconvolution > CLIJ 3D Deconvolution (GUI)```. With many plugins installed, CLIJ is near the bottom of the Plugins menu; you can also type "CLIJ 3D Deconvolution" in Fiji's search bar.

![image](https://github.com/user-attachments/assets/8b3584b4-d4d2-41b2-b17d-6a6a7cdb8131)

###  Deconvolve Bars Image 

Open the bars image and the bars PSF. Choose the bars image as the ```Input image```, and on the ```Measured``` tab choose the bars PSF as the ```PSF image```. Press ```Run```.

A deconvolved image should appear. Scroll through the z stack and compare it to the original. If the deconvolution fails, the log at the bottom of the window says why.

Feel free to try the options: hovering over one shows what it does, and the log describes each run.

![The GUI after a run](images/gui_after_run.png)

![Bars input and deconvolved](images/bars_input_vs_deconvolved_xy.png)

More on the options: [CLIJ 3D Deconvolution GUI](deconvolution-gui.md).




