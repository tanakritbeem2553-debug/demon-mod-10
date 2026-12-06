package com.demonawakening.client;

import com.demonawakening.DemonAwakening;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

/** หน้าต่างระบบสีดำ ตัวอักษรแดง + ตราปีศาจ
 *  PROMPT : "เจ้าจงยืมพลังข้าซะ" (เลือดต่ำ/จะตาย) → ยอมรับ = มีอนิเมชัน
 *  ANGRY  : "ข้าจะยึดร่างกายนี้ให้ได้" (หลังกดไม่ยอมรับ) */
public class DemonScreen extends Screen {
	public enum Mode { PROMPT, ANGRY }

	private static final Identifier EMBLEM = new Identifier(DemonAwakening.MOD_ID, "textures/gui/eye_big.png");
	private static final Identifier EMBLEM_ANGRY = new Identifier(DemonAwakening.MOD_ID, "textures/gui/eye_angry.png");

	private static final int ANIM_TICKS = 45;
	private static final int RED = 0xFFFF2020, DARK_RED = 0xFFB00000;

	private final Mode mode;
	private int age;
	private int animAge = -1;         // >= 0 คือกำลังเล่นอนิเมชันหลังกดยอมรับ
	private String animText = "";

	public DemonScreen(Mode mode) {
		super(Text.literal("Demon"));
		this.mode = mode;
	}

	@Override
	protected void init() {
		int cx = width / 2;
		int by = height / 2 + 62;
		if (mode == Mode.ANGRY) {
			addDrawableChild(ButtonWidget.builder(Text.literal("ปิด").formatted(Formatting.RED), b -> close())
				.dimensions(cx - 50, by, 100, 24).build());
		} else {
			addDrawableChild(ButtonWidget.builder(Text.literal("ยอมรับ").formatted(Formatting.RED, Formatting.BOLD), b -> answer(true))
				.dimensions(cx - 110, by, 100, 24).build());
			addDrawableChild(ButtonWidget.builder(Text.literal("ไม่ยอมรับ").formatted(Formatting.RED, Formatting.BOLD), b -> answer(false))
				.dimensions(cx + 10, by, 100, 24).build());
		}
	}

	private void answer(boolean yes) {
		PacketByteBuf buf = PacketByteBufs.create();
		buf.writeBoolean(yes);
		ClientPlayNetworking.send(DemonAwakening.C2S_ANSWER, buf);
		if (yes) {
			animText = "พลังปีศาจตื่นขึ้นแล้ว...";
			animAge = 0;
			clearChildren();   // เอาปุ่มออก
		} else {
			client.setScreen(new DemonScreen(Mode.ANGRY));
		}
	}

	@Override public void tick() {
		age++;
		if (animAge >= 0 && ++animAge >= ANIM_TICKS) close();
	}
	@Override public boolean shouldPause() { return false; }
	@Override public boolean shouldCloseOnEsc() { return mode == Mode.ANGRY; }

	private void outline(DrawContext c, int x1, int y1, int x2, int y2, int col) {
		c.fill(x1, y1, x2, y1 + 1, col); c.fill(x1, y2 - 1, x2, y2, col);
		c.fill(x1, y1, x1 + 1, y2, col); c.fill(x2 - 1, y1, x2, y2, col);
	}

	private void bigText(DrawContext c, String s, int cx, int y, float sc, int color) {
		MatrixStack m = c.getMatrices();
		m.push(); m.translate(cx, y, 0); m.scale(sc, sc, 1f);
		c.drawCenteredTextWithShadow(textRenderer, Text.literal(s), 0, 0, color);
		m.pop();
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		float t = age + delta;
		boolean angry = mode == Mode.ANGRY;
		boolean anim = animAge >= 0;
		float p = anim ? Math.min(1f, (animAge + delta) / ANIM_TICKS) : 0f;

		ctx.fill(0, 0, width, height, angry ? 0xD8000000 : 0xC8000000);   // พื้นหลังดำ

		int pw = 290, ph = 210;
		int px = (width - pw) / 2, py = (height - ph) / 2 - 10;
		int cx = width / 2, cy = py + 78;

		MatrixStack m = ctx.getMatrices();
		m.push();
		if (angry) m.translate((float) Math.sin(t * 2.7f) * 2f, (float) Math.cos(t * 3.1f) * 1.5f, 0);
		else if (anim) m.translate((float) Math.sin(t * 3.3f) * 3f * (1 - p), (float) Math.cos(t * 2.9f) * 2f * (1 - p), 0);

		// หน้าต่างสีดำ ขอบแดง
		ctx.fill(px - 4, py - 4, px + pw + 4, py + ph + 4, 0xFF2A0000);
		ctx.fill(px, py, px + pw, py + ph, 0xFF000000);
		outline(ctx, px, py, px + pw, py + ph, 0xFFD01010);
		outline(ctx, px + 5, py + 5, px + pw - 5, py + ph - 5, 0xFF601010);
		ctx.fill(px + 5, py + 5, px + pw - 5, py + 21, 0xFF160000);
		ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(angry ? "[ !! คำเตือนจากระบบ !! ]" : "[ ระบบ : SYSTEM ]"), cx, py + 9, RED);
		for (int i = 0; i < 4; i++) {   // มุมประดับ
			int ax = (i % 2 == 0) ? px - 8 : px + pw + 2, ay = (i < 2) ? py - 8 : py + ph + 2;
			ctx.fill(ax, ay, ax + 6, ay + 6, 0xFFD01010);
		}

		// ตราปีศาจ: เต้นเป็นจังหวะ / ตอนยอมรับจะขยายใหญ่ขึ้น
		float s;
		if (anim) s = 1f + 1.7f * p * p + 0.08f * (float) Math.sin(t * 0.8f);
		else if (angry) s = 1.05f + 0.10f * (float) Math.sin(t * 0.45f);
		else s = 1f + 0.06f * (float) Math.sin(t * 0.2f);
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		m.push();
		m.translate(cx, cy, 0);
		m.scale(s, s, 1f);
		ctx.drawTexture(angry ? EMBLEM_ANGRY : EMBLEM, -64, -64, 128, 128, 0, 0, 512, 512, 512, 512);
		m.pop();
		RenderSystem.disableBlend();

		// ข้อความ (สีแดงทั้งหมด)
		if (anim) {
			bigText(ctx, animText, cx, py + 168, 1.5f, (((int) t / 2) % 2 == 0) ? RED : DARK_RED);
		} else if (angry) {
			bigText(ctx, "ข้าจะยึดร่างกายนี้ให้ได้", cx, py + 150, 1.6f, (((int) t / 3) % 2 == 0) ? RED : DARK_RED);
		} else {
			bigText(ctx, "เจ้าจงยืมพลังข้าซะ", cx, py + 150, 1.9f, RED);
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("— ยอมรับหรือไม่? —"), cx, py + 172, DARK_RED);
		}
		m.pop();

		if (anim) {   // วงแหวนพลังขยายออก + แฟลชแดงเต็มจอ
			for (int i = 0; i < 3; i++) {
				float q = p * 1.3f - i * 0.2f;
				if (q <= 0f || q >= 1f) continue;
				int r = (int) (q * Math.max(width, height) * 0.6f);
				int al = (int) ((1f - q) * 230);
				outline(ctx, cx - r, cy - r, cx + r, cy + r, (al << 24) | 0xFF2020);
				outline(ctx, cx - r - 1, cy - r - 1, cx + r + 1, cy + r + 1, (al << 24) | 0xAA0000);
			}
			int fa = (int) (Math.sin(p * Math.PI) * 170);
			ctx.fill(0, 0, width, height, (fa << 24) | 0xFF2020);
		}

		super.render(ctx, mouseX, mouseY, delta);   // ปุ่ม (ไม่สั่นตามหน้าต่าง)
	}
}
