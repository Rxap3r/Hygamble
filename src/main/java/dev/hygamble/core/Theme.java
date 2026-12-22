package dev.hygamble.core;

/** Colours of one visual style, 0xRRGGBB. */
public enum Theme {
	NEON("Neon Vegas", "JACKPOT", 0xD0142F, 0x8E0C22, 0xFFC93C, 0xFFF1C9, 0xE0177B, 0xFFE27A, 0xFF3CB4,
			0x2A0A33, 0x8A0B4B, 0xD6182F, 0xFFF6DC, new int[] {0xFFD23C, 0xFF3CAC, 0x3CF2FF, 0x7DFF5A, 0xFFFFFF}),
	FANTASY("Dark Fantasy", "ARCHFIEND", 0x4B4658, 0x2F2B3A, 0x8D43E0, 0x211A2E, 0x2F2B3A, 0xD9B3FF, 0xA03CFF,
			0x17131E, 0x4A1430, 0x8A1024, 0xFFB070, new int[] {0xFF5A1F, 0xFF9A3C, 0xB04BFF, 0xE02040});

	public final String title;
	public final String sign;
	public final int body;
	public final int bodyDark;
	public final int trim;
	public final int drum;
	public final int marquee;
	public final int text;
	public final int glow;
	public final int panel;
	public final int button;
	public final int die;
	public final int pip;
	public final int[] particles;

	Theme(String title, String sign, int body, int bodyDark, int trim, int drum, int marquee, int text, int glow,
			int panel, int button, int die, int pip, int[] particles) {
		this.title = title;
		this.sign = sign;
		this.body = body;
		this.bodyDark = bodyDark;
		this.trim = trim;
		this.drum = drum;
		this.marquee = marquee;
		this.text = text;
		this.glow = glow;
		this.panel = panel;
		this.button = button;
		this.die = die;
		this.pip = pip;
		this.particles = particles;
	}

	public Theme next() {
		return values()[(ordinal() + 1) % values().length];
	}
}
