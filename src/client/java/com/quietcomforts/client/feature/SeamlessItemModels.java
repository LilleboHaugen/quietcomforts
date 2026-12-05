package com.quietcomforts.client.feature;

import com.quietcomforts.config.ConfigManager;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.Direction;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Seamless Item Models: items drawn from a flat texture (most items, held or dropped) are a front face, a back face
 * and a thin side strip along every edge of their opaque pixels. Two things open see-through lines between them:
 * <ul>
 *   <li>When a model is baked, vanilla pulls each face's texture coordinates a little toward the face's centre (to
 *   keep neighbouring atlas textures from bleeding in). The front and back faces span the whole texture, so their
 *   pixels slide inward by up to {@code 8 × 4 / atlas size} units at the item's edge, while the side strips stay
 *   put. This is the main cause.</li>
 *   <li>Each strip's texture coordinates run exactly from one texel edge to the next, so the GPU can pick the
 *   transparent neighbouring texel at the strip's edges.</li>
 * </ul>
 * For generated item models only, the texture coordinates are spread out beforehand so vanilla's pull lands them
 * exactly on the pixel edges again; each strip samples a little inside its own texel; and each strip is made a hair
 * bigger and moved a hair into its pixel, so it tucks under the front and back faces. Block models keep vanilla's
 * pull. Item textures have transparent borders, so sampling right up to their edge doesn't bleed.
 *
 * <p>Models are built when resources load, so turning this on or off reloads resources (the settings screen does).
 */
public final class SeamlessItemModels {
	/** How far each strip grows and moves into its pixel, in model units (a model is 16 units wide). */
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
	public static void adjustStrips(List<BlockElement> strips, float texelWidth, float texelHeight) {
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
				// A strip along the top or bottom edge of a pixel run: a hair longer, moved a hair into the pixel.
				lengthen(strip, Direction.Axis.X);
				float inward = direction == Direction.UP ? -GROW : GROW;
				strip.from.y += inward;
				strip.to.y += inward;
				inset(uvs, 1, 3, texelHeight);
			} else {
				lengthen(strip, Direction.Axis.Y);
				// Vanilla gives a strip on a pixel's left edge an EAST face and one on its right edge a WEST face.
				float inward = direction == Direction.EAST ? GROW : -GROW;
				strip.from.x += inward;
				strip.to.x += inward;
				inset(uvs, 0, 2, texelWidth);
			}
		}
	}

	/**
	 * Spreads the texture coordinates of every face of a generated item model so that, after vanilla's bake pulls them
	 * toward each face's centre by {@link TextureAtlasSprite#uvShrinkRatio()}, they end where vanilla first put them.
	 */
	public static void undoUvShrink(BlockModel model, Function<Material, TextureAtlasSprite> sprites) {
		for (BlockElement element : model.getElements()) {
			for (BlockElementFace face : element.faces.values()) {
				float[] uvs = face.uv().uvs;
				if (uvs == null) {
					continue;
				}
				float shrink = sprites.apply(model.getMaterial(face.texture())).uvShrinkRatio();
				if (shrink <= 0 || shrink >= 1) {
					continue;
				}
				// Vanilla: u' = lerp(shrink, u, centre). Solved for u, around the same centre.
				float centreU = (uvs[0] + uvs[2]) / 2;
				float centreV = (uvs[1] + uvs[3]) / 2;
				uvs[0] = centreU + (uvs[0] - centreU) / (1 - shrink);
				uvs[2] = centreU + (uvs[2] - centreU) / (1 - shrink);
				uvs[1] = centreV + (uvs[1] - centreV) / (1 - shrink);
				uvs[3] = centreV + (uvs[3] - centreV) / (1 - shrink);
			}
		}
	}

	/** Grows the strip by {@link #GROW} at both ends along {@code axis}, whichever end vanilla stored first. */
	private static void lengthen(BlockElement strip, Direction.Axis axis) {
		if (axis == Direction.Axis.X) {
			float grow = strip.from.x <= strip.to.x ? GROW : -GROW;
			strip.from.x -= grow;
			strip.to.x += grow;
		} else {
			float grow = strip.from.y <= strip.to.y ? GROW : -GROW;
			strip.from.y -= grow;
			strip.to.y += grow;
		}
	}

	/** Moves the two texture coordinates {@code uvs[a]} and {@code uvs[b]}, one texel apart, toward each other. */
	private static void inset(float[] uvs, int a, int b, float texel) {
		float amount = UV_INSET * texel * Math.signum(uvs[b] - uvs[a]);
		uvs[a] += amount;
		uvs[b] -= amount;
	}
}
