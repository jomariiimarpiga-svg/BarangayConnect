package com.barangayconnect.ui.components;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;

/**
 * Base class for custom-painted components that expose a Swing accessibility context.
 *
 * <p>{@link JComponent#getAccessibleContext()} returns its context field as-is. Unlike controls
 * such as {@code JPanel}, a direct {@code JComponent} subclass must create that context itself.
 * This base class gives custom graphics an appropriate canvas role and a non-null context.</p>
 */
public abstract class AccessibleCanvasComponent extends JComponent {

    @Override
    public final AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = createAccessibleContext();
        }
        return accessibleContext;
    }

    /** Allows a specialized canvas such as an avatar to expose a more specific accessible role. */
    protected AccessibleCanvasContext createAccessibleContext() {
        return new AccessibleCanvasContext();
    }

    /** Adds the accessible name and description after the concrete component's state is ready. */
    protected final void setAccessibleMetadata(String name, String description) {
        AccessibleContext context = getAccessibleContext();
        context.setAccessibleName(name);
        context.setAccessibleDescription(description);
    }

    /** Updates the description as the custom visualization changes state or data. */
    protected final void setAccessibleDescription(String description) {
        getAccessibleContext().setAccessibleDescription(description);
    }

    /** Accessible representation of a custom-painted canvas. */
    protected class AccessibleCanvasContext extends AccessibleJComponent {
        @Override
        public AccessibleRole getAccessibleRole() {
            return AccessibleRole.CANVAS;
        }
    }
}
