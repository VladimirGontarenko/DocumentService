package com.example.documentservice.util;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class DocumentNumberGenerator {

    @Value("${app.document.number.prefix:DOC}")
    private String prefix;

    @Value("${app.document.number.separator:-}")
    private String separator;

    @Value("${app.document.number.sequence-length:6}")
    private int sequenceLength;

    private final AtomicInteger sequence = new AtomicInteger(1);
    private final DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyyMMdd");

    public String generate() {
        String datePart = LocalDateTime.now().format(dateFormatter);
        int seq = sequence.getAndIncrement() % (int) Math.pow(10, sequenceLength);
        String sequencePart = String.format("%0" + sequenceLength + "d", seq);

        return prefix + separator + datePart + separator + sequencePart;
    }
}
