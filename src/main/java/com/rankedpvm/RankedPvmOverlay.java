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
 * unless the player chooses otherwise.
 */
class RankedPvmOverlay extends OverlayPanel
{
	private static final Color GOLD = new Color(232, 180, 60);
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
		return super.render(graphics);
	}
}
