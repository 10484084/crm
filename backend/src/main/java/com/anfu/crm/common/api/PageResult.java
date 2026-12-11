package com.anfu.crm.common.api;

import java.util.List;

public record PageResult<T>(List<T> list, long total, long page, long size) {
}
