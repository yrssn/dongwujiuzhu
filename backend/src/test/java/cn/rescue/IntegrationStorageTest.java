package cn.rescue;

import static org.junit.jupiter.api.Assertions.*;

import cn.rescue.dao.IntegrationConfigMapper;
import cn.rescue.service.IntegrationService;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(
    properties = {
      "spring.datasource.url=jdbc:h2:mem:configstorage;MODE=MySQL;DB_CLOSE_DELAY=-1",
      "rescue.seed=false"
    })
class IntegrationStorageTest {
  @Autowired IntegrationService service;
  @Autowired IntegrationConfigMapper mapper;

  @Test
  void secretIsEncryptedAndBlankUpdatesPreserveIt() {
    Map<String, Object> form = new HashMap<>(service.adminView());
    form.put("aiKey", "server-private-secret-for-encryption-test");
    Map<String, Object> saved = service.save(form, 1L);
    String stored = mapper.selectById(1L).configJson;
    assertFalse(stored.contains("server-private-secret-for-encryption-test"));
    assertTrue(stored.contains("aiSecret"));
    assertEquals(true, saved.get("aiKeyConfigured"));
    assertFalse(service.publicView().containsKey("aiSecret"));
    form = new HashMap<>(saved);
    form.put("aiKey", "");
    service.save(form, 1L);
    assertEquals(true, service.adminView().get("aiKeyConfigured"));
    assertEquals(2, mapper.selectById(1L).version);
  }
}
