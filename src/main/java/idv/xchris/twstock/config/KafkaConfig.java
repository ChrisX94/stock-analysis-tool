package idv.xchris.twstock.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class KafkaConfig {

    @Value("${spring.kafka.bootstrap-servers:localhost:9092}")
    private String bootstrapServers;


    @Bean
    public KafkaTemplate<String, String> kafkaTemplate() {
        return new KafkaTemplate<>(producerFactory());
    }

    @Bean
    public ProducerFactory<String, String> producerFactory() {
        Map<String, Object> configProps = new HashMap<>();

        // 這裡設定你的 Kafka 位置 (Docker 映射出的 9092)
        configProps.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        // 設定 Key 和 Value 的序列化方式 (因為我們要傳日期字串)
        configProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        configProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        // 增加連線超時設定，避免一直嘗試
        configProps.put(ProducerConfig.MAX_BLOCK_MS_CONFIG, 5000);
        // 額外練習點：高併發優化
        configProps.put(ProducerConfig.ACKS_CONFIG, "all"); // 確保訊息確實寫入
        configProps.put(ProducerConfig.RETRIES_CONFIG, 3);   // 失敗自動重試發送

        return new DefaultKafkaProducerFactory<>(configProps);
    }
    @Bean
    public NewTopic stockFetchTasksTopic() {
        return TopicBuilder.name("stock-fetch-tasks")
                .partitions(1)
                .replicas(1)
                .build();
    }
}