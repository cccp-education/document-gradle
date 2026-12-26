// SPDX-License-Identifier: Apache-2.0
package education.cccp.document

import org.gradle.api.provider.Property

/**
 * Verification DSL block for document verification tasks.
 */
public class VerificationDsl(
    public val htmlLinks: Property<Boolean>,
)
