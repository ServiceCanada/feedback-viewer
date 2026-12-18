package ca.gc.tbs.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class CleanupWordsTest {

  @Test
  void foldDropsAccentsAndSurroundingPunctuation() {
    assertThat(CleanupWords.fold("Québec")).isEqualTo("quebec");
    assertThat(CleanupWords.fold("teacher,")).isEqualTo("teacher");
    assertThat(CleanupWords.fold("(Teacher).")).isEqualTo("teacher");
    assertThat(CleanupWords.fold("brother-in-law")).isEqualTo("brother-in-law");
  }

  @Test
  void failsStartupWhenACleanupFileIsMissing() {
    CleanupWords words = new CleanupWords("/cleanup-missing/");

    assertThatThrownBy(words::init)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("/cleanup-missing/")
        .hasCauseInstanceOf(IOException.class);
  }
}
