package com.rankedpvm;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.TextAttribute;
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
 * Optional rank card, styled like the Ranked PvM stream overlay: tier emblem, tier, SR, a bar for progress through the tier
 * and the SR to the next one. Off by default; hidden in the raid unless the player chooses otherwise. After your SR changes,
 * where it came from ("+29 SR this raid", then damage +14, uptime +8 ...) shows under the rank in the same card for a few
 * seconds and fades out. Only your own rank; nothing during a fight.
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
	private static final Color MUTED = new Color(0xa7afbb);
	private static final Color UP = new Color(0x6fdc9c);
	private static final Color DOWN = new Color(0xef7a6b);
	private static final int W = 250;
	private static final int PAD = 10;
	private static final int EMB = 52;
	private static final long SHOW_MS = 12_000;
	private static final long FADE_MS = 2_500;

	private static final Font TIER_FONT = tracked(new Font(Font.SANS_SERIF, Font.BOLD, 11), 0.12f);
	private static final Font BRAND_FONT = tracked(new Font(Font.SANS_SERIF, Font.BOLD, 8), 0.16f);
	private static final Font SR_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 26);
	private static final Font SMALL_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 11);
	private static final Font SUB_FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 10);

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

	private static Font tracked(Font f, float tracking)
	{
		return f.deriveFont(Collections.singletonMap(TextAttribute.TRACKING, tracking));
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
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		// size from the "Rank card size" setting (75-200%); the card is drawn at that size, so text stays sharp
		float scale = Math.max(0.75f, Math.min(2f, config.cardSize() / 100f));
		java.awt.geom.AffineTransform before = g.getTransform();
		g.scale(scale, scale);

		int ti = tierIndex(tier);
		Color tc = ti < 0 ? MUTED : COLOURS[ti][0];
		Color hi = ti < 0 ? INK : COLOURS[ti][1];

		RankedPvmPlugin.Breakdown b = activeBreakdown();
		float fade = b == null ? 0f : fadeFor();
		int rankH = PAD * 2 + EMB + 4;
		int changeH = b == null ? 0 : 22 + 15 * b.parts.size();
		int h = rankH + changeH;

		// card: dark gradient, thin border, tier stripe on the left
		RoundRectangle2D card = new RoundRectangle2D.Float(0, 0, W, h, 14, 14);
		g.setPaint(new GradientPaint(0, 0, new Color(18, 20, 25, 235), 0, h, new Color(11, 12, 16, 235)));
		g.fill(card);
		g.setColor(new Color(255, 255, 255, 20));
		g.setStroke(new BasicStroke(1f));
		g.draw(card);
		java.awt.Shape oldClip = g.getClip();
		g.clip(card);
		g.setColor(tc);
		g.fillRect(0, 0, 4, h);
		g.setClip(oldClip);

		// emblem
		BufferedImage emblem = ti < 0 ? null : emblems.get(tier);
		int ey = PAD + 2;
		if (emblem != null)
		{
			g.drawImage(emblem, PAD + 2, ey, EMB, EMB, null);
		}

		int x = PAD + 2 + EMB + 10;
		int right = W - PAD - 2;

		// tier name and brand
		g.setFont(TIER_FONT);
		g.setColor(hi);
		String name = tier.toUpperCase();
		g.drawString(name, x, PAD + 12);
		int nameEnd = x + g.getFontMetrics().stringWidth(name);
		g.setFont(BRAND_FONT);
		String brand = "TFA RANKED";
		int brandX = right - g.getFontMetrics().stringWidth(brand);
		if (brandX > nameEnd + 8 && scale >= 0.9f)    // long tier names (Eye of the Archive) take the whole line; too small to read under 90%
		{
			g.setColor(new Color(MUTED.getRed(), MUTED.getGreen(), MUTED.getBlue(), 180));
			g.drawString(brand, brandX, PAD + 11);
		}

		// SR
		g.setFont(SR_FONT);
		g.setColor(INK);
		String srText = String.valueOf(sr);
		int srY = PAD + 38;
		g.drawString(srText, x, srY);
		int srW = g.getFontMetrics().stringWidth(srText);
		g.setFont(SMALL_FONT);
		g.setColor(MUTED);
		g.drawString("SR", x + srW + 4, srY);

		// progress through the tier
		Integer toNext = plugin.getOverlayToNext();
		Integer floor = plugin.getOverlayFloor();
		int barY = srY + 6;
		int barW = right - x;
		g.setColor(new Color(255, 255, 255, 20));
		g.fillRoundRect(x, barY, barW, 5, 5, 5);
		if (toNext != null && floor != null && sr + toNext > floor)
		{
			float p = Math.max(0f, Math.min(1f, (sr - floor) / (float) (sr + toNext - floor)));
			int fw = Math.max(5, Math.round(barW * p));
			g.setPaint(new GradientPaint(x, 0, tc, x + fw, 0, hi));
			g.fillRoundRect(x, barY, fw, 5, 5, 5);
		}
		else if (toNext == null)
		{
			g.setPaint(new GradientPaint(x, 0, tc, x + barW, 0, hi));
			g.fillRoundRect(x, barY, barW, 5, 5, 5);
		}

		// SR to the next tier
		g.setFont(SUB_FONT);
		g.setColor(MUTED);
		String next = plugin.getOverlayNextTier();
		String sub = toNext == null || next == null ? "Top tier"
			: toNext + " SR to " + ("Eye of the Archive".equals(next) ? "the Eye" : next);
		g.drawString(sub, x, barY + 17);

		// where the last SR change came from, under the rank
		if (b != null)
		{
			int y = rankH;
			g.setColor(new Color(255, 255, 255, Math.round(18 * fade)));
			g.drawLine(PAD + 2, y - 2, right, y - 2);
			g.setFont(SMALL_FONT);
			g.setColor(alpha(b.change >= 0 ? UP : DOWN, fade));
			g.drawString((b.change > 0 ? "+" : "") + b.change + " SR this raid", PAD + 6, y + 13);
			g.setFont(SUB_FONT);
			FontMetrics fm = g.getFontMetrics();
			int ly = y + 13;
			for (String[] p : b.parts)
			{
				ly += 15;
				g.setColor(alpha(MUTED, fade));
				g.drawString(p[0], PAD + 14, ly);
				g.setColor(alpha(p[1].startsWith("-") ? DOWN : UP, fade));
				g.drawString(p[1], right - fm.stringWidth(p[1]), ly);
			}
		}
		g.setTransform(before);
		return new Dimension(Math.round(W * scale), Math.round(h * scale));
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
