package chatmap.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import chatmap.application.port.provider.ChatProvider;

final class DefaultServiceIntegrationsTest {

    @Test
    void keepsInteractiveProviderSet() {
        assertEquals(List.of(
                "Claude Code (CLI)", "Codex (CLI)", "Gemini (CLI)",
                "Claude (web)", "ChatGPT (web)", "Gemini (web)"),
                DefaultServiceIntegrations.create()
                        .chatProviders()
                        .stream()
                        .map(ChatProvider::name)
                        .toList());
    }
}
