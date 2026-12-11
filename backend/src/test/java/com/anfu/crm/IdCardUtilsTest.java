package com.anfu.crm;

import com.anfu.crm.common.util.IdCardUtils;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IdCardUtilsTest {

    @Test
    void validatesChecksum() {
        assertThat(IdCardUtils.isValid("11010519491231002X")).isTrue();
        assertThat(IdCardUtils.isValid("110105194912310021")).isFalse();
        assertThat(IdCardUtils.isValid("12345")).isFalse();
        assertThat(IdCardUtils.isValid(null)).isFalse();
    }
}
