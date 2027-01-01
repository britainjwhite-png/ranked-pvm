package com.rankedpvm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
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

		p.showUploadsOff(false);
		settle();
		String off = visible(p);
		assertFalse(off, off.contains("1748 SR") || off.contains("&lt; you") || off.contains("[Open my report card]") || off.contains("[Delete my data]"));
		assertTrue(off.contains("Ranks are off") && off.contains("Curator"));		// the tier list itself stays
		assertTrue(noRankIcon(p));
		assertFalse("empty headings", off.contains("YOUR TFA RANK") || off.contains("TAXPAYERS CLAN"));
		assertTrue(on.contains("YOUR TFA RANK"));

		p.showUploadsOff(true);		// this PC still has data on the server: it can be deleted without turning uploads back on
		settle();
		assertTrue(visible(p).contains("[Delete my data]"));

		p.showLinkCode("ABC123");		// and they come back when there is something to show
		p.showRank("Curator", 1748, 3, "ranked", "damage", "switch speed", 32, "Eye of the Archive", 82);
		settle();
		assertTrue(visible(p).contains("TAXPAYERS CLAN") && visible(p).contains("YOUR TFA RANK") && visible(p).contains("[New code]"));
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
	public void placementSaysHowManyRaidsAndHidesTheNumber() throws Exception
	{
		RankedPvmPanel p = new RankedPvmPanel();
		p.showStatus("Uploads on. 10 rooms sent from this PC.");
		p.showSetup(RankedPvmPlugin.Logger.READY, true);
		p.showPlacement(new int[]{2, 6}, "Keeper");
		p.showRank(null, 1446, 12, "x", "uptime", "specs", 2, "Warden", 121);
		p.showLinkOffer();
		settle();
		String t = visible(p);
		assertTrue(t, t.contains("Placement: 2 of 6 raids") && t.contains("4 more raids") && t.contains("Keeper") && !t.contains("1446"));
		assertTrue(t.contains("In the clan?") && !t.contains("/link ") && t.contains("[Help]") && !t.contains("[Copy my rank card]"));
		picture(p, "placing");
		p.showLinkCode("ABC123");
		p.showLinkOffer();
		settle();
		assertTrue(visible(p).contains("/link ABC123"));
	}

	@Test
	public void rankedShowsRecentRaidsAndTheCard() throws Exception
	{
		JsonArray rows = new Gson().fromJson("[{\"start\":\"2026-12-31T18:00:29.000Z\",\"sr\":1723,\"change\":5},{\"start\":\"2026-12-30T05:45:03.000Z\",\"sr\":1718,\"change\":-4},{\"start\":\"2026-12-30T05:24:32.000Z\",\"sr\":1722,\"change\":null}]", JsonArray.class);
		assertNull(RankedPvmPlugin.recentFrom(rows, true));
		RankedPvmPanel p = new RankedPvmPanel();
		p.showStatus("Uploads on. 5 rooms sent from this PC.");
		p.showSetup(RankedPvmPlugin.Logger.READY, true);
		p.showPlacement(null, null);
		p.showRecent(RankedPvmPlugin.recentFrom(rows, false));
		p.showRank("Curator", 1723, 5, "ranked", "damage", "switch speed", 33, "Eye of the Archive", 107);
		p.showLadder(null, "Curator");
		p.showCopy(true);
		p.showLinked();
		settle();
		String t = visible(p);
		assertTrue(t, t.contains("RECENT RAIDS") && t.contains("1723 SR") && t.contains("+5") && t.contains("-4") && t.contains("[Copy my rank card]"));
		picture(p, "ranked");
		p.showUploadsOff(false);
		settle();
		assertFalse(visible(p).contains("RECENT RAIDS") || visible(p).contains("[Copy my rank card]"));
	}

	@Test
	public void theRankCardDrawsForEveryTier() throws Exception
	{
		String[] tiers = {"Initiate", "Scribe", "Keeper", "Warden", "Curator", "Eye of the Archive"};
		for (int i = 0; i < 6; i++)
		{
			BufferedImage img = RankCard.draw(new RankCard.Info("Wwwwwwwwwwww", tiers[i], 1723, i % 2 == 0 ? 5 : -12, "x", 107, "switch speed", 133));
			assertEquals(560, img.getWidth());
			ImageIO.write(img, "png", new File("build/card-" + i + ".png"));
		}
		ImageIO.write(RankCard.draw(new RankCard.Info("Downfall Os", "Curator", 1723, 5, "Eye of the Archive", 107, "damage", 33)), "png", new File("build/card-me.png"));
	}

	@Test
	public void everyReasonARaidWasLeftOutIsSaidPlainly()
	{
		assertTrue(RankedPvmPlugin.whyNot("practice").contains("practice mode") && !RankedPvmPlugin.whyNot("practice").contains("Combat Logger"));
		assertTrue(RankedPvmPlugin.whyNot("late").contains("Archive Guardian"));
		assertTrue(RankedPvmPlugin.whyNot("partial").contains("missing"));
		assertTrue(RankedPvmPlugin.whyNot(null).contains("Combat Logger"));
		for (String w : new String[]{"solo", "no_damage", "no_data", "other_name", "file"})
		{
			assertFalse(w, RankedPvmPlugin.whyNot(w).contains("find it on runelogs"));		// it was found: never blame the upload
		}
		assertTrue(RankedPvmPlugin.needsSetup(null) && RankedPvmPlugin.needsSetup("no_damage"));
		assertFalse(RankedPvmPlugin.needsSetup("solo") || RankedPvmPlugin.needsSetup("practice") || RankedPvmPlugin.needsSetup("other_name"));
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

	/** A drop in SR says what caused it, and a preseason line can be shown to everyone. */
	@Test
	public void saysWhySrMoved() throws Exception
	{
		com.google.gson.JsonObject why = new com.google.gson.Gson().fromJson("{'damage':-9.2,'spec use':2.4,'uptime':0.2}", com.google.gson.JsonObject.class);
		assertEquals("Damage -9, Specs +2", RankedPvmPlugin.whyLine(why));
		assertNull(RankedPvmPlugin.whyLine(null));
		com.google.gson.JsonObject c = new com.google.gson.Gson().fromJson("{'kc_gained':22,'logged':14,'share':0.64}", com.google.gson.JsonObject.class);
		assertEquals("Logged 14 of your last 22 raids", RankedPvmPlugin.coverageLine(c));
		assertNull(RankedPvmPlugin.coverageLine(null));
		assertTrue(RankedPvmPlugin.sameName("High-Bred", "high bred") && !RankedPvmPlugin.sameName("Main", "Alt"));
		RankedPvmPanel p = new RankedPvmPanel();
		p.showNote("Preseason: ranks are still settling.");
		p.showWhy("Damage -9, Specs +2", "Logged 14 of your last 22 raids");
		p.showRank("Warden", 1623, -7, "ranked", "specs", "damage", 32, "Curator", 94);
		settle();
		String v = visible(p);
		assertTrue(v, v.contains("Preseason") && v.contains("Damage -9, Specs +2") && v.contains("own usual") && v.contains("Logged 14 of your last 22"));
		if (System.getProperty("panelShot") != null || System.getenv("PANEL_SHOT") != null)
		{
			p.setSize(225, 900);
			layoutAll(p);
			java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(225, 900, java.awt.image.BufferedImage.TYPE_INT_RGB);
			p.paint(img.createGraphics());
			javax.imageio.ImageIO.write(img, "png", new java.io.File(System.getenv("PANEL_SHOT")));
		}
		p.showWhy(null, null);
		p.showRank("Warden", 1630, 7, "ranked", "specs", "damage", 33, "Curator", 87);
		p.showNote(null);
		settle();
		assertFalse(visible(p).contains("own usual") || visible(p).contains("Logged 14"));
	}

	private static void layoutAll(java.awt.Container c)
	{
		c.doLayout();
		for (java.awt.Component x : c.getComponents())
		{
			if (x instanceof java.awt.Container)
			{
				layoutAll((java.awt.Container) x);
			}
		}
	}
}
