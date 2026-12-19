package com.vidyasetu.cloudflare;

import java.util.List;

public record D1BatchStatement(String sql, List<Object> params) {
}
