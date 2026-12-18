package ca.gc.tbs.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class GlinerNameFinderTest {

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"  "})
  void failsStartupWhenTheModelPathIsUnset(String modelPath) {
    assertThatThrownBy(() -> new GlinerNameFinder(modelPath).init())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("GLINER_MODEL_PATH");
  }

  @Test
  void failsStartupWhenTheModelDirectoryIsMissing(@TempDir Path tempDir) {
    String missing = tempDir.resolve("missing").toString();

    assertThatThrownBy(() -> new GlinerNameFinder(missing).init())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining(missing);
  }
}
