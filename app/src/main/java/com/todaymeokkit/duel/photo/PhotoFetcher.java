package com.todaymeokkit.duel.photo;

import java.net.URI;
import java.util.Optional;

/** 허용된 사진 주소의 바이트를 한 번 받아 온다. 저장하지 않고 그대로 브라우저에 전달한다. */
public interface PhotoFetcher {
    record Image(String contentType, byte[] bytes) {}

    Optional<Image> fetch(URI uri);
}
