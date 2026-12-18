package ru.voltusv.golempets.client;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.network.PacketDistributor;
import ru.voltusv.golempets.golem.core.domain.GolemState;
import ru.voltusv.golempets.golem.core.domain.ProblemCode;
import ru.voltusv.golempets.golem.farmer.domain.CropType;
import ru.voltusv.golempets.golem.farmer.domain.FarmerConfig;
import ru.voltusv.golempets.network.FarmerMenu;
import ru.voltusv.golempets.network.StartGolemBindPayload;
import ru.voltusv.golempets.network.ToggleGolemWorkPayload;
import ru.voltusv.golempets.network.UpdateFarmerConfigPayload;

/**
 * Клиентский экран GUI управления големом-фермером.
 * Отображает статус, слайдер радиуса зоны, переключатели культур и вспашки, кнопки паузы/перепривязки и слоты инвентаря.
 */
public class FarmerScreen extends AbstractContainerScreen<FarmerMenu> {

    private static final int COLOR_BORDER = 0xFF373737;
    private static final int COLOR_PANEL = 0xFFC6C6C6;
    private static final int COLOR_SLOT = 0xFF8B8B8B;
    private static final int COLOR_TEXT = 0x404040;
    private static final int COLOR_TEXT_WARNING = 0x8A5A00;
    private static final int COLOR_TEXT_ERROR = 0xAA0000;

    private ZoneRadiusSlider zoneSlider;
    private final Map<CropType, Button> cropButtons = new EnumMap<>(CropType.class);
    private Button tillButton;
    private Button pauseButton;

    // Последнее значение радиуса, пришедшее с сервера (чтобы ползунок не дёргался назад при перетаскивании)
    private int lastSyncedRadius;

    /**
     * Создаёт экран управления фермером и задаёт базовые размеры окна контейнера.
     *
     * @param menu            связанный клиентский контейнер {@link FarmerMenu}
     * @param playerInventory инвентарь игрока
     * @param title           заголовок окна
     */
    public FarmerScreen(FarmerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 220;
        this.imageHeight = 250;
    }

    /**
     * Создаёт и размещает все интерактивные виджеты окна при его открытии или изменении размера клиента.
     */
    @Override
    protected void init() {
        super.init();
        this.cropButtons.clear();

        int x = this.leftPos;
        int y = this.topPos;

        this.lastSyncedRadius = clampRadius(this.menu.getZoneRadius());

        // Слайдер радиуса рабочей зоны (2..8 -> от 5×5 до 17×17)
        this.zoneSlider =
                this.addRenderableWidget(new ZoneRadiusSlider(x + 10, y + 30, 200, 18, this.lastSyncedRadius));

        // 4 кнопки переключения культур
        addCropButton(CropType.WHEAT, x + 10, y + 52);
        addCropButton(CropType.CARROT, x + 112, y + 52);
        addCropButton(CropType.POTATO, x + 10, y + 72);
        addCropButton(CropType.BEETROOT, x + 112, y + 72);

        // Кнопка переключения вспашки земли
        this.tillButton = this.addRenderableWidget(Button.builder(
                        Component.empty(),
                        button -> sendConfigUpdate(
                                currentSliderRadius(), !this.menu.isTillSoil(), this.menu.getCropsMask()))
                .bounds(x + 10, y + 94, 200, 18)
                .build());

        // Кнопка паузы / возобновления работы
        this.pauseButton = this.addRenderableWidget(Button.builder(
                        Component.empty(),
                        button -> PacketDistributor.sendToServer(
                                new ToggleGolemWorkPayload(this.menu.getEntityId(), !this.menu.isPaused())))
                .bounds(x + 10, y + 116, 98, 18)
                .build());

        // Кнопка перепривязки основного сундука
        this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.golempets.farmer.rebind"),
                        button -> PacketDistributor.sendToServer(new StartGolemBindPayload(this.menu.getEntityId())))
                .bounds(x + 112, y + 116, 98, 18)
                .build());

        updateWidgetsFromMenu();
    }

    /**
     * Добавляет кнопку-переключатель для указанной культуры, инвертирующую её бит в маске при нажатии.
     */
    private void addCropButton(CropType crop, int x, int y) {
        Button button = this.addRenderableWidget(Button.builder(Component.empty(), btn -> {
                    int newMask = this.menu.getCropsMask() ^ (1 << crop.ordinal());
                    sendConfigUpdate(currentSliderRadius(), this.menu.isTillSoil(), newMask);
                })
                .bounds(x, y, 98, 18)
                .build());
        this.cropButtons.put(crop, button);
    }

    /** Обновляет состояние виджетов на каждом клиентском тике по синхронизированным данным контейнера. */
    @Override
    protected void containerTick() {
        super.containerTick();
        updateWidgetsFromMenu();
    }

    /**
     * Синхронизирует подписи кнопок и положение слайдера с актуальными данными, пришедшими от сервера.
     */
    private void updateWidgetsFromMenu() {
        int serverRadius = clampRadius(this.menu.getZoneRadius());
        if (this.zoneSlider != null && serverRadius != this.lastSyncedRadius) {
            this.lastSyncedRadius = serverRadius;
            this.zoneSlider.syncFromServer(serverRadius);
        }

        int mask = this.menu.getCropsMask();
        for (Map.Entry<CropType, Button> entry : this.cropButtons.entrySet()) {
            CropType crop = entry.getKey();
            boolean enabled = (mask & (1 << crop.ordinal())) != 0;
            entry.getValue()
                    .setMessage(formatToggleLabel(
                            enabled,
                            Component.translatable(
                                    "gui.golempets.crop." + crop.name().toLowerCase(Locale.ROOT))));
        }

        if (this.tillButton != null) {
            this.tillButton.setMessage(formatToggleLabel(
                    this.menu.isTillSoil(), Component.translatable("gui.golempets.farmer.till_soil")));
        }

        if (this.pauseButton != null) {
            String key = this.menu.isPaused() ? "gui.golempets.farmer.resume" : "gui.golempets.farmer.pause";
            this.pauseButton.setMessage(Component.translatable(key));
        }
    }

    /**
     * Отправляет на сервер пакет {@link UpdateFarmerConfigPayload} с новыми настройками фермера.
     */
    private void sendConfigUpdate(int radius, boolean tillSoil, int cropsMask) {
        PacketDistributor.sendToServer(
                new UpdateFarmerConfigPayload(this.menu.getEntityId(), clampRadius(radius), tillSoil, cropsMask));
    }

    private int currentSliderRadius() {
        return this.zoneSlider != null ? this.zoneSlider.getSelectedRadius() : clampRadius(this.menu.getZoneRadius());
    }

    /**
     * Рисует рамку, серый фон панели и ячейки всех 42 слотов контейнера.
     */
    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;

        // Тёмная рамка и серый фон окна
        graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, COLOR_BORDER);
        graphics.fill(x + 1, y + 1, x + this.imageWidth - 1, y + this.imageHeight - 1, COLOR_PANEL);

        // Квадратики для всех слотов (рамка 18×18 + внутренняя ячейка 16×16)
        for (Slot slot : this.menu.slots) {
            int sx = x + slot.x;
            int sy = y + slot.y;
            graphics.fill(sx - 1, sy - 1, sx + 17, sy + 17, COLOR_BORDER);
            graphics.fill(sx, sy, sx + 16, sy + 16, COLOR_SLOT);
        }
    }

    /**
     * Отрисовывает заголовок, строку статуса с цветовой индикацией и подпись инвентаря голема.
     */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, 10, 6, COLOR_TEXT, false);

        ProblemCode stopReason = this.menu.getStopReason();
        int statusColor =
                stopReason != null ? COLOR_TEXT_ERROR : (this.menu.isPaused() ? COLOR_TEXT_WARNING : COLOR_TEXT);
        graphics.drawString(this.font, buildStatusText(stopReason), 10, 18, statusColor, false);

        graphics.drawString(
                this.font, Component.translatable("gui.golempets.farmer.inventory"), 56, 138, COLOR_TEXT, false);
    }

    /**
     * Отрисовывает экран контейнера и всплывающую подсказку предмета под курсором.
     */
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    /**
     * Формирует локализованную строку статуса голема с учётом причины остановки и ручной паузы.
     */
    private Component buildStatusText(ProblemCode stopReason) {
        if (stopReason != null) {
            GolemState state = this.menu.getGolemState();
            return Component.translatable(
                    "gui.golempets.status.with_reason",
                    Component.translatable("gui.golempets.state." + state.name().toLowerCase(Locale.ROOT)),
                    Component.translatable(
                            "gui.golempets.problem." + stopReason.name().toLowerCase(Locale.ROOT)));
        }
        if (this.menu.isPaused()) {
            return Component.translatable("gui.golempets.status.paused");
        }
        GolemState state = this.menu.getGolemState();
        return Component.translatable(
                "gui.golempets.status",
                Component.translatable("gui.golempets.state." + state.name().toLowerCase(Locale.ROOT)));
    }

    /** Добавляет префикс {@code [✓] } или {@code [ ] } к подписи кнопки-переключателя. */
    private static Component formatToggleLabel(boolean enabled, Component name) {
        return Component.literal(enabled ? "[✓] " : "[ ] ").append(name);
    }

    private static int clampRadius(int radius) {
        return Math.clamp(radius, FarmerConfig.MIN_RADIUS, FarmerConfig.MAX_RADIUS);
    }

    /** Переводит целочисленный радиус зоны в нормализованную позицию ползунка {@code [0.0..1.0]}. */
    private static double radiusToValue(int radius) {
        return (double) (clampRadius(radius) - FarmerConfig.MIN_RADIUS)
                / (FarmerConfig.MAX_RADIUS - FarmerConfig.MIN_RADIUS);
    }

    /** Переводит позицию ползунка {@code [0.0..1.0]} обратно в целочисленный радиус с округлением. */
    private static int valueToRadius(double value) {
        return clampRadius(FarmerConfig.MIN_RADIUS
                + (int) Math.round(value * (FarmerConfig.MAX_RADIUS - FarmerConfig.MIN_RADIUS)));
    }

    /**
     * Ползунок выбора радиуса рабочей зоны фермера (от {@code 5×5} до {@code 17×17} с шагом 2 блока).
     * Отправляет обновление на сервер только при изменении целочисленного значения радиуса.
     */
    private final class ZoneRadiusSlider extends AbstractSliderButton {

        private int lastSentRadius;

        private ZoneRadiusSlider(int x, int y, int width, int height, int initialRadius) {
            super(x, y, width, height, Component.empty(), radiusToValue(initialRadius));
            this.lastSentRadius = clampRadius(initialRadius);
            updateMessage();
        }

        private int getSelectedRadius() {
            return valueToRadius(this.value);
        }

        /** Обновляет позицию бегунка по значению радиуса, полученному от сервера, без повторной отправки пакета. */
        private void syncFromServer(int serverRadius) {
            int clamped = clampRadius(serverRadius);
            this.lastSentRadius = clamped;
            if (getSelectedRadius() != clamped) {
                this.value = radiusToValue(clamped);
                updateMessage();
            }
        }

        /** Обновляет подпись ползунка с текущим размером стороны квадрата ({@code N×N}). */
        @Override
        protected void updateMessage() {
            int side = getSelectedRadius() * 2 + 1;
            this.setMessage(Component.translatable("gui.golempets.farmer.zone", side, side));
        }

        /** Отправляет обновлённый конфиг на сервер, если округлённый радиус изменился. */
        @Override
        protected void applyValue() {
            int newRadius = getSelectedRadius();
            if (newRadius != this.lastSentRadius) {
                this.lastSentRadius = newRadius;
                sendConfigUpdate(newRadius, FarmerScreen.this.menu.isTillSoil(), FarmerScreen.this.menu.getCropsMask());
            }
        }
    }
}
