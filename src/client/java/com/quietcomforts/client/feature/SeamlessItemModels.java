package com.quietcomforts.client.feature;

import com.quietcomforts.config.ConfigManager;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.core.Direction;

import java.util.List;
import java.util.Map;

/**
 * Seamless Item Models: items drawn from a flat texture (most items, held or dropped) get their thickness from a row
 * of thin side strips around every opaque pixel. Each strip's texture coordinates run exactly from one texel edge to
 * the next, so at the strip's edges the GPU can pick the neighbouring texel instead; when that one is transparent the
 * pixel is cut out, and thin see-through lines show along the item's edges. Here each strip samples a little inside
 * its own texel, and the strip is made a hair bigger so it overlaps the front and back faces and its neighbours.
 * Nothing changes on screen except the lines going away.
 *
 * <p>Models are built when resources load, so turning this on or off reloads resources (the settings screen does).
 */
public final class SeamlessItemModels {
	/** How far each strip grows, in model units (a model is 16 units wide): far below one pixel of a 16x texture. */
	private static final float GROW = 0.008F;
	/** How far inside its texel a strip samples, as a fraction of a texel. */
	private static final float UV_INSET = 0.25F;

	private SeamlessItemModels() {
	}

	public static boolean enabled() {
		return ConfigManager.get().seamlessItemModels.enabled;
	}

	/**
	 * Adjusts the side strips vanilla made for one texture layer, in place. {@code texelWidth} and {@code texelHeight}
	 * are the size of one texel in model units.
	 */
	public static void adjust(List<BlockElement> strips, float texelWidth, float texelHeight) {
		for (BlockElement strip : strips) {
			if (strip.faces.size() != 1) {
				continue;
			}
			Map.Entry<Direction, BlockElementFace> face = strip.faces.entrySet().iterator().next();
			float[] uvs = face.getValue().uv().uvs;
			if (uvs == null) {
				continue;
			}
			Direction direction = face.getKey();
			// Slightly thicker than the item, so the strip tucks under the front and back faces.
			strip.from.z -= GROW;
			strip.to.z += GROW;
			if (direction.getAxis() == Direction.Axis.Y) {
				// A strip along the top or bottom edge of a pixel run: longer by a hair, moved a hair into the pixel.
				strip.from.x -= GROW;
				strip.to.x += GROW;
				float inward = direction == Direction.UP ? -GROW : GROW;
				strip.from.y += inward;
				strip.to.y += inward;
				inset(uvs, 1, 3, texelHeight);
			} else {
				strip.from.y -= GROW;
				strip.to.y += GROW;
				// Vanilla gives a strip on a pixel's left edge an EAST face and one on its right edge a WEST face.
				float inward = direction == Direction.EAST ? GROW : -GROW;
				strip.from.x += inward;
				strip.to.x += inward;
				inset(uvs, 0, 2, texelWidth);
			}
		}
	}

	/** Moves the two texture coordinates {@code uvs[a]} and {@code uvs[b]}, one texel apart, toward each other. */
	private static void inset(float[] uvs, int a, int b, float texel) {
		float amount = UV_INSET * texel * Math.signum(uvs[b] - uvs[a]);
		uvs[a] += amount;
		uvs[b] -= amount;
	}
}
