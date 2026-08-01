package nextpos.app.nextpos.security.onboarding;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class OnboardingSecretLoggingArchitectureTest {
    @Test
    void onboardingAndVerificationLogsDoNotReferenceSecretVariables() throws Exception {
        Path sourceRoot = locateSourceRoot();
        try (var files = Files.walk(sourceRoot)) {
            var violations = files.filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> {
                        String value = path.toString();
                        return value.contains("onboarding") || value.contains("Onboarding")
                                || value.contains("EmailVerificationServiceImpl");
                    })
                    .filter(path -> {
                        try {
                            String source = Files.readString(path);
                            return source.matches("(?s).*log\\.[a-z]+\\([^;]*(rawOtp|rawToken|onboardingToken|password)[^;]*;.*");
                        } catch (Exception error) {
                            throw new IllegalStateException(error);
                        }
                    })
                    .map(Path::toString)
                    .toList();
            assertThat(violations).as("source files logging onboarding secrets").isEmpty();
        }
    }

    private Path locateSourceRoot() {
        Path direct = Path.of("src", "main", "java");
        return Files.exists(direct) ? direct : Path.of("backend", "src", "main", "java");
    }
}
