package com.rankedpvm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import javax.imageio.ImageIO;
import org.junit.Test;

/**
 * Draws the rank overlay off-screen with made-up numbers (no game needed), in both styles: checks its size, that the size
 * setting scales it and that it hides when it should, and saves build/overlay-preview-*.png to look at.
 */
public class OverlayRenderTest
{
	private static class FakePlugin extends RankedPvmPlugin
	{
		String tier = "Curator";
		Integer sr = 1748;
		Integer toNext = 82;
		Integer floor = 1717;
		boolean inRaid;
		Breakdown change;
		int[] placement;

		@Override public String getOverlayTier() { return tier; }
		@Override public Integer getOverlaySr() { return sr; }
		@Override public Integer getOverlayToNext() { return toNext; }
		@Override public String getOverlayNextTier() { return "Eye of the Archive"; }
		@Override public Integer getOverlayFloor() { return floor; }
		@Override public Breakdown getBreakdown() { return change; }
		@Override public int[] getOverlayPlacement() { return placement; }
		@Override boolean isInRaid() { return inRaid; }
	}

	private static RankedPvmConfig config(boolean show, boolean inRaids, int size, RankedPvmConfig.RankStyle style)
	{
		return new RankedPvmConfig()
		{
			@Override public boolean showOverlay() { return show; }
			@Override public boolean overlayInRaids() { return inRaids; }
			@Override public int cardSize() { return size; }
			@Override public RankStyle cardStyle() { return style; }
		};
	}

	private static final RankedPvmConfig.RankStyle BADGE = RankedPvmConfig.RankStyle.BADGE;
	private static final RankedPvmConfig.RankStyle MINIMAL = RankedPvmConfig.RankStyle.MINIMAL;

	private static Dimension draw(FakePlugin p, RankedPvmConfig c, String name) throws Exception
	{
		RankedPvmOverlay o = new RankedPvmOverlay(p, c);
		BufferedImage img = new BufferedImage(320, 300, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		g.setColor(new Color(74, 82, 44));   // something like the game behind it
		g.fillRect(0, 0, 320, 300);
		g.translate(16, 16);
		Dimension d = o.render(g);
		g.dispose();
		new File("build").mkdirs();
		ImageIO.write(img, "png", new File("build/overlay-preview-" + name + ".png"));
		return d;
	}

	private static RankedPvmPlugin.Breakdown change()
	{
		return new RankedPvmPlugin.Breakdown(29, Arrays.asList(
			new String[]{"Damage", "+14"}, new String[]{"Uptime", "+8"}, new String[]{"Spec use", "+9"}, new String[]{"Survival", "-2"}));
	}

	@Test
	public void badgeStyle() throws Exception
	{
		Dimension d = draw(new FakePlugin(), config(true, false, 100, BADGE), "badge");
		assertTrue(d.width >= 68 && d.width < 100);
		FakePlugin p = new FakePlugin();
		p.change = change();
		Dimension withChange = draw(p, config(true, false, 100, BADGE), "badge-change");
		assertEquals(d.height + 19 + 15 * 4, withChange.height);
	}

	@Test
	public void minimalStyle() throws Exception
	{
		Dimension d = draw(new FakePlugin(), config(true, false, 100, MINIMAL), "minimal");
		assertEquals(40, d.height);
		FakePlugin p = new FakePlugin();
		p.change = change();
		Dimension withChange = draw(p, config(true, false, 100, MINIMAL), "minimal-change");
		assertEquals(40 + 16 + 15 * 4 + 4, withChange.height);
	}

	@Test
	public void topTierHasAFullRingAndNoNextTier() throws Exception
	{
		FakePlugin p = new FakePlugin();
		p.tier = "Eye of the Archive";
		p.sr = 1904;
		p.toNext = null;
		p.floor = 1830;
		assertTrue(draw(p, config(true, false, 100, BADGE), "badge-eye").width > 84);   // the long name fits inside
		assertNotNull(draw(p, config(true, false, 100, MINIMAL), "minimal-eye"));
	}

	@Test
	public void placementShowsRaidsDoneNotSr() throws Exception
	{
		FakePlugin p = new FakePlugin();
		p.tier = null;
		assertNull(draw(p, config(true, false, 100, BADGE), "nothing"));
		p.placement = new int[]{2, 6};
		assertNotNull(draw(p, config(true, false, 100, BADGE), "badge-placing"));
		assertNotNull(draw(p, config(true, false, 100, MINIMAL), "minimal-placing"));
	}

	@Test
	public void sizeSetting() throws Exception
	{
		Dimension normal = draw(new FakePlugin(), config(true, false, 100, BADGE), "badge-100");
		Dimension half = draw(new FakePlugin(), config(true, false, 50, BADGE), "badge-50");
		Dimension capped = draw(new FakePlugin(), config(true, false, 900, BADGE), "badge-max");
		assertTrue(half.height < normal.height && half.height > normal.height / 2);   // the emblem halves, the text stays readable
		assertTrue(capped.height > normal.height * 1.8 && capped.height < normal.height * 2.2);   // capped at 200%
		FakePlugin p = new FakePlugin();
		p.sr = 1723;
		p.change = new RankedPvmPlugin.Breakdown(5, Arrays.asList(new String[]{"Damage", "+5"}, new String[]{"Uptime", "+4"},
			new String[]{"Specs", "-3"}, new String[]{"Survival", "-1"}, new String[]{"More raids counted", "+1"}));
		for (int size : new int[]{50, 85, 100, 150})
		{
			draw(p, config(true, false, size, BADGE), "badge-c" + size);
			draw(p, config(true, false, size, MINIMAL), "minimal-c" + size);
		}
	}

	@Test
	public void hiddenWhenOffOrInARaid() throws Exception
	{
		assertNull(draw(new FakePlugin(), config(false, false, 100, BADGE), "off"));
		FakePlugin p = new FakePlugin();
		p.inRaid = true;
		assertNull(draw(p, config(true, false, 100, BADGE), "raid"));
		assertNotNull(draw(p, config(true, true, 100, MINIMAL), "raid-allowed"));
	}
}
