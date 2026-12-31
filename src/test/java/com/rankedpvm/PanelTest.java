package com.rankedpvm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.Arrays;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import org.junit.Test;

/** With uploads off the side panel must show nothing from the server (it used to keep the emblem, "< you" and card button). */
public class PanelTest
{
	private static String visible(Container c)
	{
		StringBuilder sb = new StringBuilder();
		for (Component x : c.getComponents())
		{
			if (!x.isVisible())
			{
				continue;
			}
			if (x instanceof JLabel)
			{
				sb.append(((JLabel) x).getText()).append('|');
			}
			if (x instanceof JButton)
			{
				sb.append('[').append(((JButton) x).getText()).append(']');
			}
			if (x instanceof Container)
			{
				sb.append(visible((Container) x));
			}
		}
		return sb.toString();
	}

	private static void settle() throws Exception
	{
		SwingUtilities.invokeAndWait(() -> { });
	}

	@Test
	public void turningUploadsOffClearsEverythingFromTheServer() throws Exception
	{
		RankedPvmPanel p = new RankedPvmPanel();
		p.showRank("Curator", 1748, 3, "ranked", "damage", "switch speed", 32, "Eye of the Archive", 82);
		p.showLadder(null, "Curator");
		p.showCardLink(true);
		p.showDelete(true);
		settle();
		String on = visible(p);
		assertTrue(on.contains("1748 SR") && on.contains("&lt; you") && on.contains("[Open my report card]") && on.contains("[Delete my data]"));

		p.showUploadsOff();
		settle();
		String off = visible(p);
		assertFalse(off, off.contains("1748 SR") || off.contains("&lt; you") || off.contains("[Open my report card]") || off.contains("[Delete my data]"));
		assertTrue(off.contains("Upload rooms for TFA ranks") && off.contains("Curator"));		// the tier list itself stays
		assertTrue(noRankIcon(p));
		assertFalse("empty headings", off.contains("YOUR TFA RANK") || off.contains("DISCORD"));
		assertTrue(on.contains("YOUR TFA RANK"));

		p.showLinkCode("ABC123");		// and they come back when there is something to show
		p.showRank("Curator", 1748, 3, "ranked", "damage", "switch speed", 32, "Eye of the Archive", 82);
		settle();
		assertTrue(visible(p).contains("DISCORD") && visible(p).contains("YOUR TFA RANK") && visible(p).contains("[New link code]"));
	}

	private static boolean noRankIcon(Container c)
	{
		return Arrays.stream(c.getComponents()).noneMatch(x ->
			x instanceof JLabel && ((JLabel) x).getText().isEmpty() && ((JLabel) x).getIcon() != null
				|| x instanceof Container && !noRankIcon((Container) x));
	}

	@Test
	public void onlyFinalRefusalsAreNotRetried()
	{
		for (int code : new int[]{400, 401, 409})
		{
			assertEquals(code, ApiClient.refusal(code).get("refused").getAsInt());
		}
		for (int code : new int[]{404, 429, 500, 502, 503, 507})
		{
			assertNull(ApiClient.refusal(code));
		}
	}
}
