package com.rankedpvm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import javax.imageio.ImageIO;
import org.junit.Test;

/**
 * Draws the rank card off-screen with made-up numbers (no game needed): checks its size and that it hides when it should,
 * and saves build/overlay-preview-*.png to look at.
 */
public class OverlayRenderTest
{
	private static class FakePlugin extends RankedPvmPlugin
	{
		String tier = "Curator";
		Integer sr = 1720;
		Integer toNext = 110;
		Integer floor = 1717;
		boolean inRaid;
		Breakdown change;

		@Override public String getOverlayTier() { return tier; }
		@Override public Integer getOverlaySr() { return sr; }
		@Override public Integer getOverlayToNext() { return toNext; }
		@Override public String getOverlayNextTier() { return "Eye of the Archive"; }
		@Override public Integer getOverlayFloor() { return floor; }
		@Override public Breakdown getBreakdown() { return change; }
		@Override boolean isInRaid() { return inRaid; }
	}

	private static RankedPvmConfig config(boolean show, boolean inRaids)
	{
		return new RankedPvmConfig()
		{
			@Override public boolean showOverlay() { return show; }
			@Override public boolean overlayInRaids() { return inRaids; }
		};
	}

	private static Dimension draw(FakePlugin p, RankedPvmConfig c, String name) throws Exception
	{
		RankedPvmOverlay o = new RankedPvmOverlay(p, c);
		BufferedImage img = new BufferedImage(300, 220, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		g.setColor(new Color(60, 52, 40));   // something like the game behind it
		g.fillRect(0, 0, 300, 220);
		g.translate(20, 20);
		Dimension d = o.render(g);
		g.dispose();
		new File("build").mkdirs();
		ImageIO.write(img, "png", new File("build/overlay-preview-" + name + ".png"));
		return d;
	}

	@Test
	public void drawsTheRankCard() throws Exception
	{
		Dimension d = draw(new FakePlugin(), config(true, false), "rank");
		assertEquals(250, d.width);
		assertEquals(76, d.height);
	}

	@Test
	public void showsTheChangeUnderTheRank() throws Exception
	{
		FakePlugin p = new FakePlugin();
		p.change = new RankedPvmPlugin.Breakdown(29, Arrays.asList(
			new String[]{"Damage", "+14"}, new String[]{"Uptime", "+8"}, new String[]{"Spec use", "+9"}, new String[]{"Survival", "-2"}));
		Dimension d = draw(p, config(true, false), "change");
		assertEquals(76 + 22 + 15 * 4, d.height);
	}

	@Test
	public void eyeOfTheArchiveHasNoNextTier() throws Exception
	{
		FakePlugin p = new FakePlugin();
		p.tier = "Eye of the Archive";
		p.sr = 1904;
		p.toNext = null;
		p.floor = 1830;
		assertEquals(250, draw(p, config(true, false), "eye").width);
	}

	@Test
	public void scalesWithTheSizeSetByAltDrag() throws Exception
	{
		FakePlugin p = new FakePlugin();
		RankedPvmOverlay o = new RankedPvmOverlay(p, config(true, false));
		o.setPreferredSize(new Dimension(375, 0));   // what RuneLite stores after Alt + drag
		BufferedImage img = new BufferedImage(420, 160, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		Dimension d = o.render(g);
		g.dispose();
		ImageIO.write(img, "png", new File("build/overlay-preview-big.png"));
		assertEquals(375, d.width);
		assertEquals(114, d.height);
	}

	@Test
	public void hiddenWhenOffOrInARaid() throws Exception
	{
		assertNull(draw(new FakePlugin(), config(false, false), "off"));
		FakePlugin p = new FakePlugin();
		p.inRaid = true;
		assertNull(draw(p, config(true, false), "raid"));
		assertEquals(250, draw(p, config(true, true), "raid-allowed").width);
	}
}
