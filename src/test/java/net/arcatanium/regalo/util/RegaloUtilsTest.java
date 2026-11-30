/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package net.arcatanium.regalo.util;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegaloUtilsTest {

    @Test
    void testValidUUID() {
        String valid = UUID.randomUUID().toString();
        assertTrue(RegaloUtils.isValidUUID(valid));
    }

    @Test
    void testInvalidUUIDString() {
        assertFalse(RegaloUtils.isValidUUID("not-a-valid-uuid"));
    }

    @Test
    void testNullUUID() {
        assertFalse(RegaloUtils.isValidUUID(null));
    }

    @Test
    void testEmptyOrBlankUUID() {
        assertFalse(RegaloUtils.isValidUUID(""));
        assertFalse(RegaloUtils.isValidUUID("   "));
    }
}
