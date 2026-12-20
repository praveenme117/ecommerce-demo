package com.example.demo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
@Configuration
@EnableAsync
class AsyncConfiguration {}
@Component
@ConditionalOnProperty(name="app.kafka.enabled", havingValue="true")
class RegistrationEvents {
  private static final Logger log = LoggerFactory.getLogger(RegistrationEvents.class);
  private final KafkaTemplate<String, String> kafka;
  RegistrationEvents(KafkaTemplate<String, String> kafka) { this.kafka = kafka; }
  @Async
  @TransactionalEventListener
  public void registered(AuthController.Registered event) {
    String id = event.id().toString();
    try {
      kafka.send("account-events", id, "{\"type\":\"account.registered\",\"accountId\":\"" + id + "\"}").whenComplete((result, error) -> { if (error != null) log.warn("Could not publish registration event", error); });
    } catch (RuntimeException error) { log.warn("Could not publish registration event", error); }
  }
}
