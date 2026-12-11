package com.anfu.crm;

import com.anfu.crm.module.lead.util.LeadUtils;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LeadUtilsTest {

    @Test
    void removesIndividualBusinessSuffixAndExtractsContact() {
        LeadUtils.ParsedName parsed = LeadUtils.parseName("张店区小明超市（个体工商户）");
        assertThat(parsed.name()).isEqualTo("张店区小明超市");
        assertThat(parsed.contact()).isNull();

        LeadUtils.ParsedName withContact = LeadUtils.parseName("博山区老李百货店（李建国）");
        assertThat(withContact.name()).isEqualTo("博山区老李百货店");
        assertThat(withContact.contact()).isEqualTo("李建国");
    }

    @Test
    void splitsAddressWithDefaultCityAndMissingDistrictSuffix() {
        LeadUtils.AddressParts parts = LeadUtils.splitAddress("山东省淄博市张店区人民西路 12 号");
        assertThat(parts.province()).isEqualTo("山东省");
        assertThat(parts.city()).isEqualTo("淄博市");
        assertThat(parts.district()).isEqualTo("张店区");
        assertThat(parts.address()).isEqualTo("人民西路12号");

        LeadUtils.AddressParts boshan = LeadUtils.splitAddress("淄博市博山城西街道45号");
        assertThat(boshan.district()).isEqualTo("博山区");
        assertThat(boshan.address()).isEqualTo("城西街道45号");

        LeadUtils.AddressParts unknown = LeadUtils.splitAddress("淄博市人民路1号");
        assertThat(unknown.district()).isEqualTo("其他");
    }
}
