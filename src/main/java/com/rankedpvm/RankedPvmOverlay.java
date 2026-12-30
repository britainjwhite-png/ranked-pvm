package com.rankedpvm;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.TextAttribute;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.util.ImageUtil;

/**
 * Optional rank overlay, no box: your tier emblem, SR and progress to the next tier, in one of two styles.
 * Badge: the emblem inside a ring that fills toward the next tier, SR and tier under it. Minimal: emblem, tier and SR on one
 * line, a thin bar and the SR to the next tier. Text is outlined so it reads on any background. After your SR changes, where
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

	private static final Font BIG = new Font(Font.SANS_SERIF, Font.BOLD, 17);
	private static final Font MID = new Font(Font.SANS_SERIF, Font.BOLD, 14);
	private static final Font LABEL = new Font(Font.SANS_SERIF, Font.BOLD, 9)
		.deriveFont(Collections.singletonMap(TextAttribute.TRACKING, 0.1f));
	private static final Font BOLD_SMALL = new Font(Font.SANS_SERIF, Font.BOLD, 11);
	private static final Font SMALL = new Font(Font.SANS_SERIF, Font.PLAIN, 10);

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
		if (!config.showOverlay() || tier == null || sr == null || (!config.overlayInRaids() && plugin.isInRaid()))
		{
			return null;
		}
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
		// size from the "Rank overlay size" setting (50-200%); drawn at that size, so text stays sharp
		float scale = Math.max(0.5f, Math.min(2f, config.cardSize() / 100f));
		AffineTransform before = g.getTransform();
		g.scale(scale, scale);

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
		RankedPvmPlugin.Breakdown b = activeBreakdown();

		Dimension d = config.cardStyle() == RankedPvmConfig.RankStyle.MINIMAL
			? minimal(g, tier, sr, hi, tc, progress, toNextText, emblem, b)
			: badge(g, tier, sr, hi, progress, emblem, b);
		g.setTransform(before);
		return new Dimension(Math.round(d.width * scale), Math.round(d.height * scale));
	}

	/** Emblem in a progress ring, SR and tier under it. */
	private Dimension badge(Graphics2D g, String tier, int sr, Color hi, float progress, BufferedImage emblem,
		RankedPvmPlugin.Breakdown b)
	{
		g.setFont(LABEL);
		int w = Math.max(84, g.getFontMetrics().stringWidth(tier.toUpperCase()) + 8);   // Eye of the Archive is wider than the ring
		if (b != null)
		{
			g.setFont(SMALL);
			for (String[] p : b.parts)
			{
				w = Math.max(w, g.getFontMetrics().stringWidth(p[0] + "  " + p[1]) + 8);
			}
		}
		float cx = w / 2f;
		float ring = 60;
		float cy = 4 + ring / 2;
		g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.setColor(new Color(0, 0, 0, 120));
		g.draw(new Ellipse2D.Float(cx - ring / 2, cy - ring / 2, ring, ring));
		if (progress > 0)
		{
			g.setColor(hi);
			g.draw(new Arc2D.Float(cx - ring / 2, cy - ring / 2, ring, ring, 90, -360f * Math.max(progress, 0.02f), Arc2D.OPEN));
		}
		if (emblem != null)
		{
			g.drawImage(emblem, Math.round(cx - 22), Math.round(cy - 22), 44, 44, null);
		}
		int y = Math.round(cy + ring / 2) + 19;
		g.setFont(BIG);
		centered(g, String.valueOf(sr), cx, y, INK);
		g.setFont(LABEL);
		y += 12;
		centered(g, tier.toUpperCase(), cx, y, hi);
		if (b != null)
		{
			float a = fadeFor();
			g.setFont(BOLD_SMALL);
			y += 17;
			centered(g, signed(b.change) + " SR", cx, y, alpha(b.change >= 0 ? UP : DOWN, a));
			g.setFont(SMALL);
			for (String[] p : b.parts)
			{
				y += 13;
				int lw = g.getFontMetrics().stringWidth(p[0] + "  ");
				int vw = g.getFontMetrics().stringWidth(p[1]);
				float x0 = cx - (lw + vw) / 2f;
				outlined(g, p[0], x0, y, alpha(MUTED, a), a);
				outlined(g, p[1], x0 + lw, y, alpha(p[1].startsWith("-") ? DOWN : UP, a), a);
			}
		}
		return new Dimension(w, y + 5);
	}

	/** Emblem, then "Curator 1748 SR" on one line, a thin bar and the SR to the next tier. */
	private Dimension minimal(Graphics2D g, String tier, int sr, Color hi, Color tc, float progress, String toNextText,
		BufferedImage emblem, RankedPvmPlugin.Breakdown b)
	{
		int e = 34;
		if (emblem != null)
		{
			g.drawImage(emblem, 0, 2, e, e, null);
		}
		int x = e + 6;
		g.setFont(MID);
		outlined(g, tier, x, 16, hi, 1f);
		int tw = g.getFontMetrics().stringWidth(tier);
		String srText = sr + " SR";
		outlined(g, srText, x + tw + 6, 16, INK, 1f);
		int lineW = tw + 6 + g.getFontMetrics().stringWidth(srText);
		int barW = Math.max(110, lineW);
		g.setColor(new Color(0, 0, 0, 150));
		g.fill(new RoundRectangle2D.Float(x, 22, barW, 4, 4, 4));
		if (progress > 0)
		{
			float fw = Math.max(4, barW * progress);
			g.setPaint(new GradientPaint(x, 0, tc, x + fw, 0, hi));
			g.fill(new RoundRectangle2D.Float(x, 22, fw, 4, 4, 4));
		}
		g.setFont(SMALL);
		outlined(g, toNextText, x, 38, MUTED, 1f);
		int w = x + barW + 2;
		int y = 40;
		if (b != null)
		{
			float a = fadeFor();
			g.setFont(BOLD_SMALL);
			y += 14;
			outlined(g, signed(b.change) + " SR this raid", x, y, alpha(b.change >= 0 ? UP : DOWN, a), a);
			g.setFont(SMALL);
			for (String[] p : b.parts)
			{
				y += 13;
				outlined(g, p[0], x + 6, y, alpha(MUTED, a), a);
				outlined(g, p[1], x + barW - g.getFontMetrics().stringWidth(p[1]), y, alpha(p[1].startsWith("-") ? DOWN : UP, a), a);
			}
			y += 4;
		}
		return new Dimension(w, y);
	}

	/** Text with a soft dark outline, so it reads on any background; fades with the text. */
	private static void outlined(Graphics2D g, String s, float x, float y, Color c, float a)
	{
		g.setColor(new Color(0, 0, 0, Math.round(200 * a)));
		for (int dx = -1; dx <= 1; dx++)
		{
			for (int dy = -1; dy <= 1; dy++)
			{
				if (dx != 0 || dy != 0)
				{
					g.drawString(s, x + dx, y + dy);
				}
			}
		}
		g.setColor(new Color(0, 0, 0, Math.round(110 * a)));
		g.drawString(s, x + 1, y + 2);
		g.setColor(c);
		g.drawString(s, x, y);
	}

	private static void centered(Graphics2D g, String s, float cx, float y, Color c)
	{
		outlined(g, s, cx - g.getFontMetrics().stringWidth(s) / 2f, y, c, c.getAlpha() / 255f);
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
