package dev.ehko.interactivecharacters.ui;

import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.asset.common.CommonAsset;
import com.hypixel.hytale.server.core.asset.common.CommonAssetModule;

import javax.annotation.Nonnull;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

public final class EditableUi {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    private static final String PACK = "dev.ehko:InteractiveCharacters";
    private static final String ASSET_PREFIX = "UI/Custom/InteractiveCharacters/Pages/";
    private static final String RES_PREFIX = "/Common/UI/Custom/InteractiveCharacters/Pages/";
    private static final String[] PAGES = { "DialoguePage.ui" };

    private EditableUi() {
    }

    public static void install(@Nonnull Path dataDir) {
        Path uiDir = dataDir.resolve("UI");
        try {
            Files.createDirectories(uiDir);
        } catch (IOException e) {
            LOGGER.at(Level.WARNING).log("Could not create UI dir %s: %s", uiDir, e.getMessage());
            return;
        }
        for (String page : PAGES) {
            Path file = uiDir.resolve(page);
            if (Files.exists(file)) continue;
            try (InputStream in = EditableUi.class.getResourceAsStream(RES_PREFIX + page)) {
                if (in != null) Files.write(file, in.readAllBytes());
            } catch (IOException e) {
                LOGGER.at(Level.WARNING).log("Could not seed UI default %s: %s", page, e.getMessage());
            }
        }
        apply(uiDir, false);
    }

    public static int reload(@Nonnull Path dataDir) {
        return apply(dataDir.resolve("UI"), true);
    }

    private static int apply(@Nonnull Path uiDir, boolean broadcast) {
        CommonAssetModule mod = CommonAssetModule.get();
        if (mod == null) return 0;
        int n = 0;
        for (String page : PAGES) {
            Path file = uiDir.resolve(page);
            if (!Files.isRegularFile(file)) continue;
            try {
                byte[] bytes = Files.readAllBytes(file);
                CommonAsset asset = new UiAsset(ASSET_PREFIX + page, bytes);
                mod.addCommonAsset(PACK, asset);
                if (broadcast) mod.sendAsset(asset, true);
                n++;
            } catch (IOException e) {
                LOGGER.at(Level.WARNING).log("Could not load UI override %s: %s", page, e.getMessage());
            }
        }
        return n;
    }

    private static final class UiAsset extends CommonAsset {
        private final byte[] bytes;

        UiAsset(@Nonnull String name, @Nonnull byte[] bytes) {
            super(name, bytes);
            this.bytes = bytes;
        }

        @Override
        protected CompletableFuture<byte[]> getBlob0() {
            return CompletableFuture.completedFuture(bytes);
        }
    }
}
