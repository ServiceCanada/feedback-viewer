package ca.gc.tbs.service;

import ca.gc.tbs.service.ContentService.NameSpan;
import io.gravitee.lab.gliner4j.GLiNER4jNER;
import io.gravitee.lab.gliner4j.schema.EntityDefinition;
import io.gravitee.lab.gliner4j.schema.EntitySpan;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Finds person names with GLiNER4j. Loads the INT8 ONNX bundle from GLINER_MODEL_PATH once at
 * startup. Startup fails when the path is unset, the directory is missing, or the bundle does not
 * load, so content is never saved without name cleaning. Not a component: only the cron job
 * declares it as a bean.
 */
public class GlinerNameFinder {
  private static final Logger logger = LoggerFactory.getLogger(GlinerNameFinder.class);

  private static final String PERSON = "person";
  private static final List<EntityDefinition> ENTITIES =
      List.of(new EntityDefinition(PERSON, "A person's name"));
  private static final String VARIANT = "onnx_quantized";
  private static final float THRESHOLD = 0.5f;

  private final String modelPath;

  private GLiNER4jNER model;

  public GlinerNameFinder(String modelPath) {
    this.modelPath = modelPath;
  }

  @PostConstruct
  public void init() {
    if (modelPath == null || modelPath.isBlank()) {
      throw new IllegalStateException("GLINER_MODEL_PATH is not set");
    }
    Path modelDir = Path.of(modelPath);
    if (!Files.isDirectory(modelDir)) {
      throw new IllegalStateException("GLiNER model directory not found: " + modelDir);
    }
    try {
      model = GLiNER4jNER.load(modelDir, ENTITIES, VARIANT);
    } catch (Exception e) {
      throw new IllegalStateException("Could not load GLiNER model from " + modelDir, e);
    }
    logger.info("GLiNER person model loaded from {}", modelDir);
  }

  @PreDestroy
  public void close() {
    if (model != null) {
      model.close();
      model = null;
    }
  }

  /** Person-name spans in the content as character offsets. */
  public List<NameSpan> find(String content) {
    List<EntitySpan> people = model.extract(content, THRESHOLD).getOrDefault(PERSON, List.of());
    return people.stream().map(span -> new NameSpan(span.start(), span.end())).toList();
  }
}
