package com.rankedpvm;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.ImageIcon;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.ImageUtil;

/**
 * Side panel: your rank, your last room, and the code for /link. Shown only between fights; it never gives
 * in-fight advice. All updates go through SwingUtilities.invokeLater.
 */
class RankedPvmPanel extends PluginPanel
{
	private final JLabel status = label("", FontManager.getRunescapeSmallFont(), Color.LIGHT_GRAY);
	private final JLabel rank = label("", FontManager.getRunescapeBoldFont(), new Color(232, 180, 60));
	private final JLabel rankDetail = label("", FontManager.getRunescapeSmallFont(), Color.WHITE);
	/** headings (and the gap under them) that only show while there is something below them */
	private final JLabel rankHead = section("Your TFA rank");
	private final JLabel linkHead = section("Taxpayers clan");
	private final java.awt.Component rankGap = Box.createVerticalStrut(12);
	private final java.awt.Component linkGap = Box.createVerticalStrut(12);
	private final JLabel link = label("", FontManager.getRunescapeSmallFont(), Color.WHITE);
	private final JLabel lastRoom = label("No room recorded yet this session.", FontManager.getRunescapeSmallFont(), Color.LIGHT_GRAY);
	private final JLabel party = label("", FontManager.getRunescapeSmallFont(), Color.WHITE);
	final JButton newCode = new JButton("Get my link code");
	final JButton openCard = new JButton("Open my report card");
	final JButton deleteData = new JButton("Delete my data");
	final JButton howRanks = new JButton("How ranks work");
	private final JPanel ladderBox = new JPanel();
	private static final String[] TIERS = {"Initiate", "Scribe", "Keeper", "Warden", "Curator", "Eye of the Archive"};
	private java.util.List<Object[]> ladder = java.util.Arrays.asList(
		new Object[]{"Initiate", 0}, new Object[]{"Scribe", 1267}, new Object[]{"Keeper", 1417},
		new Object[]{"Warden", 1567}, new Object[]{"Curator", 1717}, new Object[]{"Eye of the Archive", 1830});
	private String currentTier;
	final JButton refresh = new JButton("Refresh");
	final JButton setupGuide = new JButton("Show me how");
	final JButton help = new JButton("Help");
	final JButton copyCard = new JButton("Copy my rank card");
	private int[] placement;
	private String heading;
	private final JLabel recentHead = section("Recent raids");
	private final JPanel recentBox = new JPanel();
	private final java.awt.Component recentGap = Box.createVerticalStrut(12);
	private static final Color DONE = new Color(0x5fcf8a);
	private static final Color GOLD = new Color(232, 180, 60);
	/** one line from the server for everyone, e.g. that it's preseason */
	private final JLabel note = label("", FontManager.getRunescapeSmallFont(), Color.LIGHT_GRAY);
	/** why SR moved with the last raid, and how many raids were logged: shown under the rank */
	private String why;
	private String logged;
	private final JPanel setupBox = new JPanel();
	private final JLabel loggerStep = label("", FontManager.getRunescapeSmallFont(), Color.WHITE);
	private final JLabel liveStep = label("", FontManager.getRunescapeSmallFont(), Color.WHITE);
	private final JLabel uploadStep = label("", FontManager.getRunescapeSmallFont(), Color.WHITE);
	private final JLabel rankStep = label("", FontManager.getRunescapeSmallFont(), Color.WHITE);
	/** the setup list stays until there is a rank, and comes back if a raid wasn't ranked or uploads are off */
	private boolean ranked;
	private boolean unranked;
	private boolean uploading;
	/** for ranked players, whose setup list is gone: one line when Combat Logger isn't ready (a teammate may be logging) */
	private final JLabel loggerNote = label("", FontManager.getRunescapeSmallFont(), GOLD);

	RankedPvmPanel()
	{
		super(false);
		rankDetail.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
		link.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
		setLayout(new BorderLayout());
		setBackground(ColorScheme.DARK_GRAY_COLOR);
		JPanel body = new JPanel();
		body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
		body.setBackground(ColorScheme.DARK_GRAY_COLOR);
		body.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

		body.add(label("Ranked PvM", FontManager.getRunescapeBoldFont(), Color.WHITE));
		body.add(Box.createVerticalStrut(4));
		body.add(status);
		note.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
		note.setVisible(false);
		body.add(note);
		body.add(Box.createVerticalStrut(12));
		loggerNote.setBorder(BorderFactory.createEmptyBorder(0, 0, 12, 0));
		body.add(loggerNote);
		body.add(setupPanel());
		body.add(rankHead);
		body.add(rank);
		body.add(rankDetail);
		openCard.setAlignmentX(LEFT_ALIGNMENT);
		openCard.setVisible(false);
		body.add(openCard);
		copyCard.setAlignmentX(LEFT_ALIGNMENT);
		copyCard.setToolTipText("Copies a picture of your rank. Paste it in Discord with Ctrl+V");
		copyCard.setVisible(false);
		body.add(Box.createVerticalStrut(4));
		body.add(copyCard);
		body.add(rankGap);
		body.add(recentHead);
		recentBox.setLayout(new java.awt.GridLayout(0, 3, 6, 2));
		recentBox.setBackground(ColorScheme.DARK_GRAY_COLOR);
		recentBox.setAlignmentX(LEFT_ALIGNMENT);
		body.add(recentBox);
		body.add(recentGap);
		body.add(section("Ranks"));
		ladderBox.setLayout(new BoxLayout(ladderBox, BoxLayout.Y_AXIS));
		ladderBox.setBackground(ColorScheme.DARK_GRAY_COLOR);
		ladderBox.setAlignmentX(LEFT_ALIGNMENT);
		body.add(ladderBox);
		body.add(Box.createVerticalStrut(6));
		howRanks.setAlignmentX(LEFT_ALIGNMENT);
		body.add(howRanks);
		body.add(Box.createVerticalStrut(12));
		body.add(section("Party"));
		body.add(party);
		body.add(Box.createVerticalStrut(12));
		body.add(section("Last room"));
		body.add(lastRoom);
		body.add(Box.createVerticalStrut(12));
		body.add(linkHead);
		body.add(link);
		newCode.setAlignmentX(LEFT_ALIGNMENT);
		body.add(newCode);
		body.add(linkGap);
		refresh.setAlignmentX(LEFT_ALIGNMENT);
		body.add(refresh);
		body.add(Box.createVerticalStrut(6));
		help.setAlignmentX(LEFT_ALIGNMENT);
		help.setToolTipText("Common problems, and how to report one");
		body.add(help);
		body.add(Box.createVerticalStrut(6));
		deleteData.setAlignmentX(LEFT_ALIGNMENT);
		deleteData.setToolTipText("Delete everything this PC has sent to the Ranked PvM server");
		deleteData.setVisible(false);
		body.add(deleteData);
		add(body, BorderLayout.NORTH);
		drawLadder();
		showUploadsOff(false);
	}

	/** The first thing a new player sees: what has to be on before a raid can be ranked. */
	private JPanel setupPanel()
	{
		setupBox.setLayout(new BoxLayout(setupBox, BoxLayout.Y_AXIS));
		setupBox.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		setupBox.setAlignmentX(LEFT_ALIGNMENT);
		setupBox.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, 0, 12, 0, ColorScheme.DARK_GRAY_COLOR),
			BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(GOLD), BorderFactory.createEmptyBorder(8, 8, 8, 8))));
		setupBox.add(label("To get ranked", FontManager.getRunescapeBoldFont(), GOLD));
		for (JLabel l : new JLabel[]{loggerStep, liveStep, uploadStep, rankStep})
		{
			l.setIconTextGap(6);
			setupBox.add(Box.createVerticalStrut(6));
			setupBox.add(l);
		}
		setupBox.add(Box.createVerticalStrut(8));
		setupBox.add(label(narrow("Your own Combat Logger is the surest way. A teammate's works too, but only if you're in their RuneLite party."),
			FontManager.getRunescapeSmallFont(), Color.LIGHT_GRAY));
		setupBox.add(Box.createVerticalStrut(8));
		setupGuide.setAlignmentX(LEFT_ALIGNMENT);
		setupBox.add(setupGuide);
		return setupBox;
	}

	private static void step(JLabel l, boolean done, String text)
	{
		l.setText("<html><body style='width:122px'>" + text.replace("<b>", "<font color='#e8b43c'>").replace("</b>", "</font>") + "</body></html>");
		l.setForeground(done ? Color.LIGHT_GRAY : Color.WHITE);
		l.setIcon(new ImageIcon(box(done)));
	}

	/** A small tick box, drawn here because the game font has no tick. */
	private static BufferedImage box(boolean done)
	{
		BufferedImage img = new BufferedImage(12, 12, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(done ? DONE : Color.GRAY);
		g.drawRect(0, 0, 11, 11);
		if (done)
		{
			g.setStroke(new BasicStroke(2f));
			g.drawPolyline(new int[]{3, 5, 9}, new int[]{6, 8, 3}, 3);
		}
		g.dispose();
		return img;
	}

	void showSetup(RankedPvmPlugin.Logger logger, boolean uploads)
	{
		later(() ->
		{
			uploading = uploads;
			boolean on = logger == RankedPvmPlugin.Logger.READY || logger == RankedPvmPlugin.Logger.NOT_LIVE;
			boolean live = logger == RankedPvmPlugin.Logger.READY;
			String wrong = live ? "" : on ? "Combat Logger's live logging is off." : logger == RankedPvmPlugin.Logger.OFF ? "Combat Logger is off." : "Combat Logger isn't installed.";
			loggerNote.setText(live ? "" : narrow(wrong + " Your raids only rank if a teammate in your party logs them."));
			step(loggerStep, on, on ? "Combat Logger is on"
				: logger == RankedPvmPlugin.Logger.OFF ? "<b>Turn on Combat Logger</b>, a separate plugin"
				: "<b>Install Combat Logger</b>, a separate plugin on the Plugin Hub");
			step(liveStep, live, live ? "Live logging is on (it also needs your runelogs key)"
				: "In its settings, tick <b>Allow Live Logging</b> and add your free runelogs key");
			step(uploadStep, uploads, uploads ? "Uploads are on" : "In this plugin's settings, turn on <b>Upload rooms for TFA ranks</b>");
			step(rankStep, false, "Finish 6 raids to get a tier. SR shows from the first");
		});
	}

	/** The server says the last raid isn't on runelogs, so it couldn't be ranked. */
	void showUnranked(boolean value)
	{
		later(() -> unranked = value);
	}

	private static String narrow(String text)
	{
		return "<html><body style='width:140px'>" + text + "</body></html>";
	}

	private static JLabel label(String text, Font font, Color color)
	{
		JLabel l = new JLabel(text);
		l.setFont(font);
		l.setForeground(color);
		l.setAlignmentX(LEFT_ALIGNMENT);
		return l;
	}

	private static JLabel section(String text)
	{
		JLabel l = label(text.toUpperCase(), FontManager.getRunescapeSmallFont(), ColorScheme.LIGHT_GRAY_COLOR.darker());
		l.setBorder(BorderFactory.createEmptyBorder(0, 0, 2, 0));
		return l;
	}

	/** An empty section takes no room at all, heading included. */
	private void showSections()
	{
		boolean r = !rank.getText().isEmpty();
		rankHead.setVisible(r);
		rank.setVisible(r);
		rankDetail.setVisible(r);
		rankGap.setVisible(r);
		boolean d = !link.getText().isEmpty();
		linkHead.setVisible(d);
		link.setVisible(d);
		linkGap.setVisible(d);
		boolean h = recentBox.getComponentCount() > 0;
		recentHead.setVisible(h);
		recentBox.setVisible(h);
		recentGap.setVisible(h);
		boolean list = !ranked || unranked || !uploading;
		setupBox.setVisible(list);
		loggerNote.setVisible(!list && !loggerNote.getText().isEmpty());
	}

	private static String wrap(String text)
	{
		return "<html><body style='width:170px'>" + text + "</body></html>";
	}

	/** @param canDelete this PC still has an install on the server, so "Delete my data" stays within reach */
	void showUploadsOff(boolean canDelete)
	{
		later(() ->
		{
			status.setText(wrap("Recording your rooms on this PC. Ranks are off."));
			rank.setText("");
			rank.setIcon(null);
			rankDetail.setText("");
			link.setText("");
			newCode.setVisible(false);
			openCard.setVisible(false);
			copyCard.setVisible(false);
			recentBox.removeAll();
			placement = null;
			note.setVisible(false);
			deleteData.setVisible(canDelete);
			currentTier = null;
			unranked = false;
			drawLadder();
		});
	}

	void showStatus(String text)
	{
		later(() -> status.setText(wrap(text)));
	}

	/** The delete button shows once this PC has an install on the server. */
	void showDelete(boolean available)
	{
		later(() -> deleteData.setVisible(available));
	}

	void showLinkCode(String code)
	{
		later(() ->
		{
			link.setText(wrap("Type <b>/link " + code + "</b> in the Taxpayers Discord within 15 minutes, then press Refresh. That signs you up: your rank goes on the clan's board, and your nightly report card is posted in the Discord for members to see."));
			newCode.setText("New code");
			newCode.setVisible(true);
		});
	}

	/** Not linked: a small offer for clan members, no code until they ask for one. Keeps a code that is already showing. */
	void showLinkOffer()
	{
		later(() ->
		{
			if (!link.getText().contains("/link "))
			{
				link.setText(wrap("In the clan? Link your Discord for report cards. Everyone else can skip this."));
				newCode.setVisible(true);
			}
		});
	}

	void showPlacement(int[] done, String predicted)
	{
		later(() ->
		{
			placement = done;
			heading = predicted;
		});
	}

	void showNote(String text)
	{
		later(() ->
		{
			note.setText(text == null ? "" : wrap(text));
			note.setVisible(text != null);
		});
	}

	/** Call before showRank. @param reasons e.g. "Damage -9, Specs +2", or null; @param coverage e.g. "Logged 14 of 22 raids", or null */
	void showWhy(String reasons, String coverage)
	{
		later(() ->
		{
			why = reasons;
			logged = coverage;
		});
	}

	void showCopy(boolean available)
	{
		later(() -> copyCard.setVisible(available));
	}

	void showCopied(boolean ok)
	{
		later(() -> copyCard.setText(ok ? "Copied! Paste it in Discord" : "Couldn't copy it"));
		javax.swing.Timer t = new javax.swing.Timer(4000, e -> copyCard.setText("Copy my rank card"));
		t.setRepeats(false);
		t.start();
	}

	/** rows of {when, SR, change}, newest first; null or empty hides the section */
	void showRecent(java.util.List<String[]> rows)
	{
		later(() ->
		{
			recentBox.removeAll();
			if (rows != null)
			{
				for (String[] r : rows)
				{
					recentBox.add(label(r[0].substring(0, r[0].indexOf(',')), FontManager.getRunescapeSmallFont(), Color.LIGHT_GRAY));
					recentBox.add(label(r[1] + " SR", FontManager.getRunescapeSmallFont(), Color.WHITE));
					recentBox.add(label(r[2], FontManager.getRunescapeSmallFont(), r[2].startsWith("-") ? new Color(0xef7a6b) : DONE));
				}
			}
			recentBox.revalidate();
		});
	}

	void showLinked()
	{
		later(() ->
		{
			link.setText(wrap("Linked to your Discord account."));
			newCode.setVisible(false);
		});
	}

	void showRank(String tier, Integer sr, Integer change, String status, String best, String workOn, Integer raids,
		String nextTier, Integer srToNext)
	{
		later(() ->
		{
			ranked = sr != null;
			if (sr == null)
			{
				rank.setText("Not ranked yet");
				rank.setIcon(null);
				rankDetail.setText(wrap("Follow the steps above, then raid. SR shows from your first raid, your tier after 6."));
				return;
			}
			if (placement != null)
			{
				rank.setText("Placement: " + placement[0] + " of " + placement[1] + " raids");
				rank.setIcon(null);
				int left = placement[1] - placement[0];
				rankDetail.setText(wrap("Your tier shows after " + left + " more raid" + (left == 1 ? "" : "s") + "."
					+ (heading == null ? "" : "<br>Heading for <b>" + heading + "</b>")
					+ (best == null ? "" : "<br>Best skill: " + best) + (workOn == null ? "" : "<br>Work on: " + workOn)));
				return;
			}
			String delta = change == null || change == 0 ? "" : (change > 0 ? " (+" + change + ")" : " (" + change + ")");
			rank.setText((tier == null ? "" : tier + " · ") + sr + " SR" + delta);
			int t = java.util.Arrays.asList("Initiate", "Scribe", "Keeper", "Warden", "Curator", "Eye of the Archive").indexOf(tier);
			rank.setIcon(t < 0 ? null : new ImageIcon(ImageUtil.loadImageResource(RankedPvmPlugin.class, "tiers/" + t + ".png")));
			rank.setIconTextGap(6);
			StringBuilder sb = new StringBuilder();
			if (change != null && change != 0)
			{
				sb.append(change > 0 ? "+" : "").append(change).append(" SR from your last raid<br>");
				if (why != null)
				{
					sb.append(why).append("<br>");
				}
				if (change < 0)
				{
					sb.append("You're measured against your own usual, so a decent raid can still cost a little.<br>");
				}
			}
			if (nextTier != null && srToNext != null)
			{
				sb.append("<b>").append(srToNext).append(" SR</b> to ").append(nextTier).append("<br>");
			}
			else if (sr != null && tier != null && nextTier == null && srToNext == null && "Eye of the Archive".equals(tier))
			{
				sb.append("Top tier<br>");
			}
			if (best != null)
			{
				sb.append("Best skill: ").append(best).append("<br>");
			}
			if (workOn != null)
			{
				sb.append("Work on: ").append(workOn).append("<br>");
			}
			if (logged != null)
			{
				sb.append(logged).append("<br>");
			}
			if (raids != null)
			{
				sb.append("Ranked raids: ").append(raids);
			}
			rankDetail.setText(wrap(sb.toString()));
		});
	}

	/** The six tiers with the SR each needs; yours is gold. */
	void showLadder(java.util.List<Object[]> fromServer, String tier)
	{
		later(() ->
		{
			if (fromServer != null && fromServer.size() == TIERS.length)
			{
				ladder = fromServer;
			}
			currentTier = tier;
			drawLadder();
		});
	}

	private void drawLadder()
	{
		ladderBox.removeAll();
		for (int i = ladder.size() - 1; i >= 0; i--)
		{
			Object[] row = ladder.get(i);
			String name = (String) row[0];
			int cut = ((Number) row[1]).intValue();
			boolean mine = name.equals(currentTier);
			JLabel l = label((mine ? "<html><b>" : "<html>") + name + "  <font color='#9aa1ad'>" + (cut == 0 ? "start" : cut + " SR") + "</font>"
				+ (mine ? "  &lt; you</b>" : "") + "</html>", FontManager.getRunescapeSmallFont(), mine ? new Color(232, 180, 60) : Color.WHITE);
			int t = java.util.Arrays.asList(TIERS).indexOf(name);
			if (t >= 0)
			{
				l.setIcon(new ImageIcon(ImageUtil.resizeImage(ImageUtil.loadImageResource(RankedPvmPlugin.class, "tiers/" + t + ".png"), 16, 16)));
				l.setIconTextGap(6);
			}
			ladderBox.add(l);
		}
		ladderBox.revalidate();
		ladderBox.repaint();
	}

	void showCardLink(boolean available)
	{
		later(() -> openCard.setVisible(available));
	}

	/** lines like "Sir Loin TM: Curator 1720" for party members who shared a verified rank */
	void showParty(java.util.List<String> lines, boolean inParty)
	{
		later(() ->
		{
			if (!inParty)
			{
				party.setText(wrap("Not in a RuneLite party."));
			}
			else if (lines.isEmpty())
			{
				party.setText(wrap("No one in your party is sharing a rank yet."));
			}
			else
			{
				party.setText(wrap(String.join("<br>", lines)));
			}
		});
	}

	void showLastRoom(String text)
	{
		later(() -> lastRoom.setText(wrap(text)));
	}

	private void later(Runnable r)
	{
		SwingUtilities.invokeLater(() ->
		{
			r.run();
			showSections();
		});
	}
}
