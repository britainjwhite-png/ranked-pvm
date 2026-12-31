package com.rankedpvm;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import javax.inject.Inject;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.util.ImageUtil;

/**
 * Optional rank overlay, no box: your tier emblem, SR and progress to the next tier, in one of two styles.
 * Badge: the emblem inside a ring that fills toward the next tier, SR and tier under it. Minimal: emblem, tier and SR on one
 * line, a thin bar and the SR to the next tier. Text is the game's own font at its real size with the game's one-pixel shadow: the
 * size setting scales the emblem, and text only ever doubles, because in-between sizes blur it. After your SR changes, where
 * it came from ("+29 SR", damage +14, uptime +8 ...) shows under it for a few seconds and fades out.
 * Off by default; hidden in the raid unless the player chooses otherwise. Only your own rank; nothing during a fight.
 */
class RankedPvmOverlay extends Overlay
{
	private static final String[] TIERS = {"Initiate", "Scribe", "Keeper", "Warden", "Curator", "Eye of the Archive"};
	/** tier colour and its light version, the same as the stream overlay */
	private static final Color[][] COLOURS = {
		{new Color(0x9e6640), new Color(0xdc9e6b)}, {new Color(0xa8b0b8), new Color(0xe6eaef)},
		{new Color(0xcc9e26), new Color(0xffdb73)}, {new Color(0x219e99), new Color(0x8cebdb)},
		{new Color(0x804dc7), new Color(0xcca8ff)}, {new Color(0xcc332e), new Color(0xffb366)}};
	private static final Color INK = new Color(0xf2f4f6);
	private static final Color MUTED = new Color(0xc2c8d0);
	private static final Color UP = new Color(0x6fdc9c);
	private static final Color DOWN = new Color(0xef7a6b);
	private static final long SHOW_MS = 12_000;
	private static final long FADE_MS = 2_500;
	private static final int LINE = 15;

	private final Map<String, BufferedImage> emblems = new HashMap<>();
	private final RankedPvmPlugin plugin;
	private final RankedPvmConfig config;
	private long shownSince = -1;
	private Object showing;

	@Inject
	RankedPvmOverlay(RankedPvmPlugin plugin, RankedPvmConfig config)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
		for (int i = 0; i < TIERS.length; i++)
		{
			emblems.put(TIERS[i], ImageUtil.loadImageResource(RankedPvmPlugin.class, "tiers/" + i + "_64.png"));
		}
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		String tier = plugin.getOverlayTier();
		Integer sr = plugin.getOverlaySr();
		int[] placing = tier == null ? plugin.getOverlayPlacement() : null;
		if (!config.showOverlay() || (tier == null && placing == null) || sr == null || (!config.overlayInRaids() && plugin.isInRaid()))
		{
			return null;
		}
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);   // the game font is made of whole pixels
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		// size from the "Rank overlay size" setting (50-200%)
		float scale = Math.max(0.5f, Math.min(2f, config.cardSize() / 100f));
		int ts = scale >= 1.5f ? 2 : 1;

		int ti = tierIndex(tier);
		Color tc = ti < 0 ? MUTED : COLOURS[ti][0];
		Color hi = ti < 0 ? INK : COLOURS[ti][1];
		Integer toNext = plugin.getOverlayToNext();
		Integer floor = plugin.getOverlayFloor();
		float progress = toNext == null ? 1f
			: floor == null || sr + toNext <= floor ? 0f
			: Math.max(0f, Math.min(1f, (sr - floor) / (float) (sr + toNext - floor)));
		String next = plugin.getOverlayNextTier();
		String toNextText = toNext == null || next == null ? "Top tier"
			: toNext + " to " + ("Eye of the Archive".equals(next) ? "the Eye" : next);
		BufferedImage emblem = ti < 0 ? null : emblems.get(tier);
		RankedPvmPlugin.Breakdown b = placing == null ? activeBreakdown() : null;
		if (placing != null)
		{
			// no tier yet: the ring fills one raid at a time, and no SR is shown until it has settled
			progress = Math.min(1f, placing[0] / (float) Math.max(1, placing[1]));
			return config.cardStyle() == RankedPvmConfig.RankStyle.MINIMAL
				? minimal(g, scale, ts, "Placement", placing[0] + " of " + placing[1], INK, MUTED, progress, "Your tier shows after " + placing[1] + " raids", null, null)
				: badge(g, scale, ts, "Placement", placing[0] + "/" + placing[1], INK, progress, null, null);
		}

		return config.cardStyle() == RankedPvmConfig.RankStyle.MINIMAL
			? minimal(g, scale, ts, tier, sr + " SR", hi, tc, progress, toNextText, emblem, b)
			: badge(g, scale, ts, tier, String.valueOf(sr), hi, progress, emblem, b);
	}

	/** Emblem in a progress ring, SR and tier under it. */
	private Dimension badge(Graphics2D g, float k, int ts, String tier, String sr, Color hi, float progress, BufferedImage emblem,
		RankedPvmPlugin.Breakdown b)
	{
		Font small = font(k < 0.75f ? FontManager.getRunescapeSmallFont() : FontManager.getRunescapeFont(), ts);   // same as RuneLite's own overlays
		Font bold = font(FontManager.getRunescapeBoldFont(), ts);
		g.setFont(small);
		int w = Math.max(Math.round(68 * k), g.getFontMetrics().stringWidth(tier) + 8);   // Eye of the Archive is wider than the ring
		if (b != null)
		{
			for (String[] p : b.parts)
			{
				w = Math.max(w, g.getFontMetrics().stringWidth(p[0] + "  " + p[1]) + 8);
			}
		}
		float cx = w / 2f;
		float ring = 60 * k;
		float cy = 4 * k + ring / 2;
		g.setStroke(new BasicStroke(4f * k, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.setColor(new Color(0, 0, 0, 120));
		g.draw(new Ellipse2D.Float(cx - ring / 2, cy - ring / 2, ring, ring));
		if (progress > 0)
		{
			g.setColor(hi);
			g.draw(new Arc2D.Float(cx - ring / 2, cy - ring / 2, ring, ring, 90, -360f * Math.max(progress, 0.02f), Arc2D.OPEN));
		}
		if (emblem != null)
		{
			int e = Math.round(44 * k);
			g.drawImage(emblem, Math.round(cx - e / 2f), Math.round(cy - e / 2f), e, e, null);
		}
		int y = Math.round(cy + ring / 2 + 2 * k) + 16 * ts;
		g.setFont(bold);
		if (emblem == null)
		{
			centered(g, sr, cx, cy + 6 * ts, INK, 1f, ts);      // placement: the count sits where the emblem will be
		}
		else
		{
			centered(g, sr, cx, y, INK, 1f, ts);
			y += 14 * ts;
		}
		g.setFont(small);
		centered(g, tier, cx, y, hi, 1f, ts);
		if (b != null)
		{
			float a = fadeFor();
			g.setFont(bold);
			y += 19 * ts;
			centered(g, signed(b.change) + " SR", cx, y, b.change >= 0 ? UP : DOWN, a, ts);
			g.setFont(small);
			for (String[] p : b.parts)
			{
				y += LINE * ts;
				int lw = g.getFontMetrics().stringWidth(p[0] + "  ");
				int vw = g.getFontMetrics().stringWidth(p[1]);
				float x0 = cx - (lw + vw) / 2f;
				text(g, p[0], x0, y, INK, a, ts);
				text(g, p[1], x0 + lw, y, p[1].startsWith("-") ? DOWN : UP, a, ts);
			}
		}
		return new Dimension(w, y + 4 * ts);
	}

	/** Emblem, then "Curator 1748 SR" on one line, a thin bar and the SR to the next tier. */
	private Dimension minimal(Graphics2D g, float k, int ts, String tier, String srText, Color hi, Color tc, float progress, String toNextText,
		BufferedImage emblem, RankedPvmPlugin.Breakdown b)
	{
		Font small = font(k < 0.75f ? FontManager.getRunescapeSmallFont() : FontManager.getRunescapeFont(), ts);   // same as RuneLite's own overlays
		Font bold = font(FontManager.getRunescapeBoldFont(), ts);
		int e = emblem == null ? 0 : Math.round(38 * k);
		int textH = 40 * ts;
		int top = Math.max(0, (e - textH) / 2);      // a big emblem: the text sits beside its middle
		if (emblem != null)
		{
			g.drawImage(emblem, 0, Math.max(0, (textH - e) / 2), e, e, null);
		}
		int x = e + 6 * ts;
		g.setFont(bold);
		text(g, tier, x, top + 15 * ts, hi, 1f, ts);
		int tw = g.getFontMetrics().stringWidth(tier);
		text(g, srText, x + tw + 6 * ts, top + 15 * ts, INK, 1f, ts);
		int barW = Math.max(110 * ts, tw + 6 * ts + g.getFontMetrics().stringWidth(srText));
		int barH = 4 * ts;
		g.setColor(new Color(0, 0, 0, 150));
		g.fill(new RoundRectangle2D.Float(x, top + 20 * ts, barW, barH, barH, barH));
		if (progress > 0)
		{
			float fw = Math.max(barH, barW * progress);
			g.setPaint(new GradientPaint(x, 0, tc, x + fw, 0, hi));
			g.fill(new RoundRectangle2D.Float(x, top + 20 * ts, fw, barH, barH, barH));
		}
		g.setFont(small);
		text(g, toNextText, x, top + 37 * ts, INK, 1f, ts);
		barW = Math.max(barW, g.getFontMetrics().stringWidth(toNextText));
		int listW = barW;      // the numbers line up on the right, past the longest name
		if (b != null)
		{
			for (String[] p : b.parts)
			{
				listW = Math.max(listW, g.getFontMetrics().stringWidth(p[0] + "   " + p[1]));
			}
		}
		int w = x + listW + 2;
		int y = Math.max(e, top + textH);
		if (b != null)
		{
			float a = fadeFor();
			g.setFont(bold);
			y += 16 * ts;
			text(g, signed(b.change) + " SR this raid", x, y, b.change >= 0 ? UP : DOWN, a, ts);
			g.setFont(small);
			for (String[] p : b.parts)
			{
				y += LINE * ts;
				text(g, p[0], x, y, INK, a, ts);
				text(g, p[1], x + listW - g.getFontMetrics().stringWidth(p[1]), y, p[1].startsWith("-") ? DOWN : UP, a, ts);
			}
			y += 4 * ts;
		}
		return new Dimension(w, y);
	}

	/** The game font at its own size or exactly double. */
	private static Font font(Font f, int ts)
	{
		return ts == 1 ? f : f.deriveFont(f.getSize2D() * ts);
	}

	/** Text on whole pixels with the game's own one-pixel shadow; both fade together. */
	private static void text(Graphics2D g, String s, float x, float y, Color c, float a, int ts)
	{
		int px = Math.round(x);
		int py = Math.round(y);
		g.setColor(alpha(Color.BLACK, a));
		g.drawString(s, px + ts, py + ts);
		g.setColor(alpha(c, a));
		g.drawString(s, px, py);
	}

	private static void centered(Graphics2D g, String s, float cx, float y, Color c, float a, int ts)
	{
		text(g, s, cx - g.getFontMetrics().stringWidth(s) / 2f, y, c, a, ts);
	}

	private static String signed(int n)
	{
		return (n > 0 ? "+" : "") + n;
	}

	private static int tierIndex(String tier)
	{
		for (int i = 0; i < TIERS.length; i++)
		{
			if (TIERS[i].equals(tier))
			{
				return i;
			}
		}
		return -1;
	}

	/** The SR change to show, or null; the first frame it is drawn starts its SHOW_MS. */
	private RankedPvmPlugin.Breakdown activeBreakdown()
	{
		RankedPvmPlugin.Breakdown b = plugin.getBreakdown();
		if (b == null)
		{
			return null;
		}
		long now = System.currentTimeMillis();
		if (showing != b)
		{
			showing = b;
			shownSince = now;
		}
		if (now - shownSince > SHOW_MS)
		{
			plugin.clearBreakdown(b);
			return null;
		}
		return b;
	}

	private float fadeFor()
	{
		long age = System.currentTimeMillis() - shownSince;
		return age > SHOW_MS - FADE_MS ? Math.max(0f, (SHOW_MS - age) / (float) FADE_MS) : 1f;
	}

	private static Color alpha(Color c, float a)
	{
		return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(255 * a));
	}
}
