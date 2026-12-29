package com.rankedpvm;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.List;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

/**
 * After your SR changes: a short box with where it came from ("+29 SR: damage +14, uptime +8 ..."), shown for a few
 * seconds and then faded out. Part of the rank overlay; waits until you leave the raid if the overlay is hidden there.
 */
class RankedPvmChangeOverlay extends OverlayPanel
{
	private static final long SHOW_MS = 12_000;
	private static final long FADE_MS = 2_500;
	private static final Color UP = new Color(95, 207, 138);
	private static final Color DOWN = new Color(228, 106, 95);
	private final RankedPvmPlugin plugin;
	private final RankedPvmConfig config;
	private long shownSince = -1;
	private Object showing;

	@Inject
	RankedPvmChangeOverlay(RankedPvmPlugin plugin, RankedPvmConfig config)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
		panelComponent.setPreferredSize(new Dimension(175, 0));
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		RankedPvmPlugin.Breakdown b = plugin.getBreakdown();
		if (b == null || !config.showOverlay() || (!config.overlayInRaids() && plugin.isInRaid()))
		{
			return null;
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
			return null;
		}
		panelComponent.getChildren().add(TitleComponent.builder()
			.text((b.change > 0 ? "+" : "") + b.change + " SR")
			.color(b.change >= 0 ? UP : DOWN)
			.build());
		List<String[]> parts = b.parts;
		for (String[] p : parts)
		{
			boolean up = !p[1].startsWith("-");
			panelComponent.getChildren().add(LineComponent.builder().left(p[0]).right(p[1]).rightColor(up ? UP : DOWN).build());
		}
		Composite old = graphics.getComposite();
		if (age > SHOW_MS - FADE_MS)
		{
			float a = Math.max(0f, (SHOW_MS - age) / (float) FADE_MS);
			graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, a));
		}
		Dimension d = super.render(graphics);
		graphics.setComposite(old);
		return d;
	}
}
