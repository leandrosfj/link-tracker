package dev.linktracker.links;

import static org.assertj.core.api.Assertions.*;

import java.util.HashSet;
import org.junit.jupiter.api.Test;

class CodeGeneratorTest {
  @Test
  void generatesDistinctEightCharacterBase62Codes() {
    var codes = new HashSet<String>();
    var generator = new CodeGenerator();
    for (int i = 0; i < 2000; i++) {
      String code = generator.next();
      assertThat(code).matches("[A-Za-z0-9]{8}");
      codes.add(code);
    }
    assertThat(codes).hasSize(2000);
  }
}
