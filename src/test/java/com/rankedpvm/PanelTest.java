package com.rankedpvm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import javax.imageio.ImageIO;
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
		assertTrue(off.contains("Ranks are off") && off.contains("Curator"));		// the tier list itself stays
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

	private static void picture(RankedPvmPanel p, String name) throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			p.setSize(225, 640);
			layout(p);
			BufferedImage img = new BufferedImage(225, 640, BufferedImage.TYPE_INT_RGB);
			p.paint(img.getGraphics());
			try
			{
				ImageIO.write(img, "png", new File("build/panel-" + name + ".png"));
			}
			catch (Exception e)
			{
				throw new RuntimeException(e);
			}
		});
	}

	private static void layout(Container c)
	{
		c.doLayout();
		for (Component x : c.getComponents())
		{
			if (x instanceof Container)
			{
				layout((Container) x);
			}
		}
	}

	@Test
	public void aNewPlayerIsToldAboutCombatLoggerFirst() throws Exception
	{
		RankedPvmPanel p = new RankedPvmPanel();
		p.showParty(Arrays.asList(), false);
		p.showSetup(RankedPvmPlugin.Logger.MISSING, false);
		settle();
		String t = visible(p);
		assertTrue(t, t.contains("Install Combat Logger") && t.contains("Allow Live Logging") && t.contains("Upload rooms for TFA ranks") && t.contains("[Show me how]"));
		assertTrue(t.indexOf("Install Combat Logger") < t.indexOf("PARTY"));
		picture(p, "new");

		p.showSetup(RankedPvmPlugin.Logger.OFF, false);
		settle();
		assertTrue(visible(p).contains("Turn on Combat Logger"));
		p.showSetup(RankedPvmPlugin.Logger.NOT_LIVE, true);
		settle();
		assertTrue(visible(p).contains("Combat Logger is on") && visible(p).contains("Allow Live Logging") && visible(p).contains("Uploads are on"));
		p.showSetup(RankedPvmPlugin.Logger.READY, true);
		p.showStatus("Uploads on. 0 rooms sent from this PC.");
		p.showRank(null, null, null, null, null, null, null, null, null);
		settle();
		assertTrue(visible(p).contains("Live logging is on"));
		picture(p, "ready");
	}

	@Test
	public void theSetupListGoesOnceRankedAndComesBackIfARaidWasNotRanked() throws Exception
	{
		RankedPvmPanel p = new RankedPvmPanel();
		p.showSetup(RankedPvmPlugin.Logger.READY, true);
		p.showRank("Curator", 1723, 5, "ranked", "damage", "switch speed", 33, "Eye of the Archive", 107);
		settle();
		assertFalse(visible(p).contains("To get ranked"));
		p.showUnranked(true);
		settle();
		assertTrue(visible(p).contains("To get ranked"));
		p.showUnranked(false);
		settle();
		assertFalse(visible(p).contains("To get ranked"));
	}

	@Test
	public void aRankedPlayerIsToldWhenCombatLoggerIsOff() throws Exception
	{
		RankedPvmPanel p = new RankedPvmPanel();
		p.showStatus("Uploads on. 5 rooms sent from this PC.");
		p.showRank("Curator", 1723, 5, "ranked", "damage", "switch speed", 33, "Eye of the Archive", 107);
		p.showSetup(RankedPvmPlugin.Logger.OFF, true);
		settle();
		assertTrue(visible(p).contains("Combat Logger is off.") && !visible(p).contains("To get ranked"));
		picture(p, "ranked-off");
		p.showSetup(RankedPvmPlugin.Logger.NOT_LIVE, true);
		settle();
		assertTrue(visible(p).contains("live logging is off"));
		p.showSetup(RankedPvmPlugin.Logger.READY, true);
		settle();
		assertFalse(visible(p).contains("live logging is off") || visible(p).contains("only rank if"));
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
