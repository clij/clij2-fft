package net.clij2fft.deconvolution;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

public class RichardsonLucyCommandTest {

	@Test
	public void oneValueIsUsedForEveryChannel() {
		assertArrayEquals(new float[] { 0.52f, 0.52f, 0.52f }, RichardsonLucyCommand.perChannel("0.52", 3, "wavelength"), 0);
	}

	@Test
	public void oneValuePerChannel() {
		assertArrayEquals(new float[] { 1.5f, 2.5f }, RichardsonLucyCommand.perChannel(" 1.5 , 2.5 ", 2, "sigma XY"), 0);
	}

	@Test
	public void wrongNumberOfValuesIsRefused() {
		try {
			RichardsonLucyCommand.perChannel("1,2", 3, "cell size");
			fail("2 values for 3 entries was accepted");
		}
		catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("Expected 1 or 3 values for cell size"));
		}
	}

	@Test
	public void notANumberIsRefused() {
		try {
			RichardsonLucyCommand.perChannel("0.5,abc", 2, "wavelength");
			fail("'abc' was accepted");
		}
		catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("Not a number for wavelength"));
		}
	}
}
