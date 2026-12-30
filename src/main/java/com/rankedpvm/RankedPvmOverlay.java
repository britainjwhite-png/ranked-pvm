package com.rankedpvm;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.ComponentOrientation;
import net.runelite.client.ui.overlay.components.ImageComponent;
import net.runelite.client.ui.overlay.components.LayoutableRenderableEntity;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.SplitComponent;
import net.runelite.client.util.ImageUtil;

/**
 * Optional small box with your own tier emblem, tier, SR and the SR to the next tier. Off by default; hidden in the raid
 * unless the player chooses otherwise. After your SR changes, where it came from ("+29 SR", then damage +14, uptime +8 ...)
 * shows under the rank for a few seconds and fades out (30 Dec: was a separate box).
 */
class RankedPvmOverlay extends OverlayPanel
{
	private static final Color GOLD = new Color(232, 180, 60);
	private static final Color UP = new Color(95, 207, 138);
	private static final Color DOWN = new Color(228, 106, 95);
	private static final long SHOW_MS = 12_000;
	private static final long FADE_MS = 2_500;
	private long shownSince = -1;
	private Object showing;
	private static final String[] TIERS = {"Initiate", "Scribe", "Keeper", "Warden", "Curator", "Eye of the Archive"};
	private final Map<String, BufferedImage> emblems = new HashMap<>();
	private final RankedPvmPlugin plugin;
	private final RankedPvmConfig config;

	@Inject
	RankedPvmOverlay(RankedPvmPlugin plugin, RankedPvmConfig config)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
		panelComponent.setPreferredSize(new Dimension(175, 0));
		for (int i = 0; i < TIERS.length; i++)
		{
			emblems.put(TIERS[i], ImageUtil.loadImageResource(RankedPvmPlugin.class, "tiers/" + i + ".png"));
		}
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		String tier = plugin.getOverlayTier();
		if (!config.showOverlay() || tier == null || (!config.overlayInRaids() && plugin.isInRaid()))
		{
			return null;
		}
		LayoutableRenderableEntity lines = LineComponent.builder().left(plugin.getOverlaySr()).build();
		if (plugin.getOverlayNext() != null)
		{
			lines = SplitComponent.builder()
				.orientation(ComponentOrientation.VERTICAL)
				.first(lines)
				.second(LineComponent.builder().left(plugin.getOverlayNext()).leftColor(Color.LIGHT_GRAY).build())
				.build();
		}
		LayoutableRenderableEntity text = SplitComponent.builder()
			.orientation(ComponentOrientation.VERTICAL)
			.first(LineComponent.builder().left(tier).leftColor(GOLD).build())
			.second(lines)
			.build();
		BufferedImage emblem = emblems.get(tier);
		panelComponent.getChildren().add(emblem == null ? text : SplitComponent.builder()
			.orientation(ComponentOrientation.HORIZONTAL)
			.first(new ImageComponent(emblem))
			.second(text)
			.gap(new Point(6, 0))
			.build());
		addChange();
		return super.render(graphics);
	}

	/** The last SR change and where it came from, under the rank, for SHOW_MS, fading over the last FADE_MS. */
	private void addChange()
	{
		RankedPvmPlugin.Breakdown b = plugin.getBreakdown();
		if (b == null)
		{
			return;
		}
		long now = System.currentTimeMillis();
		if (showing != b)
		{
			showing = b;
			shownSince = now;
		}
		long age = now - shownSince;
		if (age > SHOW_MS)
		{
			plugin.clearBreakdown(b);
			return;
		}
		float a = age > SHOW_MS - FADE_MS ? Math.max(0f, (SHOW_MS - age) / (float) FADE_MS) : 1f;
		panelComponent.getChildren().add(LineComponent.builder()
			.left((b.change > 0 ? "+" : "") + b.change + " SR this raid")
			.leftColor(fade(b.change >= 0 ? UP : DOWN, a))
			.build());
		for (String[] p : b.parts)
		{
			boolean up = !p[1].startsWith("-");
			panelComponent.getChildren().add(LineComponent.builder()
				.left("  " + p[0]).leftColor(fade(Color.LIGHT_GRAY, a))
				.right(p[1]).rightColor(fade(up ? UP : DOWN, a))
				.build());
		}
	}

	private static Color fade(Color c, float a)
	{
		return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(255 * a));
	}
}
