package net.clij2fft.deconvolution;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import net.clij2fft.deconvolution.DeviceChoice.Device;

public class DeviceChoiceTest {

	private static final long GB = 1L << 30;

	private static DeviceChoice auto(Device... devices) {
		return DeviceChoice.choices(Arrays.asList(devices)).get(0);
	}

	@Test
	public void discreteGpuBeatsIntegratedGpuWithMoreMemory() {
		// integrated GPUs report the computer's shared memory as theirs
		DeviceChoice c = auto(new Device(0, "Intel UHD Graphics", true, true, 16 * GB),
			new Device(1, "NVIDIA GeForce RTX 4070", true, false, 8 * GB));
		assertArrayEquals(new int[] { 1 }, c.indices);
	}

	@Test
	public void identicalGpusAreAllUsed() {
		Device[] four = new Device[4];
		for (int i = 0; i < 4; i++) four[i] = new Device(i, "NVIDIA A10G", true, false, 24 * GB);
		DeviceChoice c = auto(four);
		assertArrayEquals(new int[] { 0, 1, 2, 3 }, c.indices);
		assertEquals("Auto: 4 x NVIDIA A10G", c.label);
	}

	@Test
	public void differentGpusUseOnlyTheBest() {
		DeviceChoice c = auto(new Device(0, "NVIDIA GeForce RTX 4080", true, false, 16 * GB),
			new Device(1, "NVIDIA GeForce RTX 5080", true, false, 17 * GB));
		assertArrayEquals(new int[] { 1 }, c.indices);
	}

	@Test
	public void cpuOnly() {
		DeviceChoice c = auto(new Device(0, "Intel Core i9 CPU", false, true, 32 * GB));
		assertArrayEquals(new int[] { 0 }, c.indices);
	}

	@Test
	public void identicalNamesGetNumberedSingleChoices() {
		List<DeviceChoice> all = DeviceChoice.choices(Arrays.asList(
			new Device(0, "NVIDIA A10G", true, false, 24 * GB), new Device(1, "NVIDIA A10G", true, false, 24 * GB)));
		// Auto, then each device on its own
		assertEquals(3, all.size());
		assertEquals("NVIDIA A10G (#1)", all.get(1).label);
		assertEquals("NVIDIA A10G (#2)", all.get(2).label);
		assertArrayEquals(new int[] { 1 }, all.get(2).indices);
		assertTrue(all.get(0).label.startsWith("Auto: 2 x "));
	}
}
