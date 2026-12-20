package com.zombieapoc.client;

import com.zombieapoc.SpawnTeammatePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class TeammateScreen extends Screen {
    private static final String[] NAMES = {"Солдат", "Боец", "Медик"};
    private static final String[] DESC = {
            "Стреляет из лука издалека",
            "Много здоровья, бьёт в ближнем бою",
            "Лечит вас и союзников, снимает заражение"
    };

    public TeammateScreen() {
        super(Text.literal("Союзники"));
    }

    private int baseY() {
        return this.height / 2 - 80;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int y = baseY();
        for (int i = 0; i < 3; i++) {
            final int v = i;
            addDrawableChild(ButtonWidget.builder(Text.literal("Позвать: " + NAMES[i]), b -> send(v))
                    .dimensions(cx - 100, y + i * 42, 200, 20).build());
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("§cУбрать всех союзников"), b -> send(-1))
                .dimensions(cx - 100, y + 3 * 42, 200, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> close())
                .dimensions(cx - 100, y + 3 * 42 + 26, 200, 20).build());
    }

    private void send(int variant) {
        ClientPlayNetworking.send(new SpawnTeammatePayload(variant));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        // Screen.render сам рисует фон и кнопки; свой renderBackground вызывать нельзя (размытие только один раз за кадр)
        super.render(ctx, mouseX, mouseY, delta);
        int cx = this.width / 2;
        int y = baseY();
        ctx.drawCenteredTextWithShadow(this.textRenderer, this.title, cx, y - 22, 0xFFFFFFFF);
        for (int i = 0; i < 3; i++) {
            ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal(DESC[i]), cx, y + i * 42 + 24, 0xFFAAAAAA);
        }
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.getKeycode() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
