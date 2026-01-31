package com.example.documentservice.util;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicInteger;
@Component
public class RegistryNumberGenerator {

    @Value("${app.registry.number.prefix:REG}")
    private String prefix;

    @Value("${app.registry.number.separator:-}")
    private String separator;

    @Value("${app.registry.number.sequence-length:8}")
    private int sequenceLength;

    private final AtomicInteger sequence = new AtomicInteger(1);
    private final DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    public String generate() {
        String timestamp = LocalDateTime.now().format(dateFormatter);
        int seq = sequence.getAndIncrement() % (int) Math.pow(10, sequenceLength);
        String sequencePart = String.format("%0" + sequenceLength + "d", seq);

        return prefix + separator + timestamp + separator + sequencePart;
    }
}
