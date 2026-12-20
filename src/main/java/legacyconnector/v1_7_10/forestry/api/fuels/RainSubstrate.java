// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.fuels;

import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;

public class RainSubstrate {
    public ItemStack item;
    public int duration;
    public float speed;
    public WeatherState weather;

    public enum WeatherState {
        CLEAR, RAIN, STORM
    }

    public RainSubstrate(ItemStack item, float speed, WeatherState weather) {
        this(item, 0, speed, weather);
    }

    public RainSubstrate(ItemStack item, int duration, float speed, WeatherState weather) {
        this.item = item;
        this.duration = duration;
        this.speed = speed;
        this.weather = weather;
    }
}
