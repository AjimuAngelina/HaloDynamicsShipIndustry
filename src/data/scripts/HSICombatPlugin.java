package data.scripts;

import java.util.List;

import org.magiclib.util.MagicUI;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseEveryFrameCombatPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.input.InputEventAPI;

import data.hullmods.HSITurbulanceShieldListenerV2;
import data.hullmods.HSITurbulanceShieldListenerV2.HSITurbulanceShieldStats;
import data.kit.HSII18nUtil;

public class HSICombatPlugin extends BaseEveryFrameCombatPlugin {
    @Override
    public void advance(float amount, List<InputEventAPI> events) {
        if (Global.getCombatEngine().getPlayerShip() != null
                && HSITurbulanceShieldListenerV2.hasShield(Global.getCombatEngine().getPlayerShip())) {
            if (Global.getCombatEngine().isUIShowingDialog()) {

            } else {
                drawFullUI();
            }
        }
    }

    protected void drawFullUI() {
        ShipAPI ship = Global.getCombatEngine().getPlayerShip();
        HSITurbulanceShieldListenerV2 s = HSITurbulanceShieldListenerV2.getInstance(ship);
        HSITurbulanceShieldStats shield = s.getShield();
        String up = HSII18nUtil.getHullModString("HSITurbulanceShieldSafe");
        if (shield.getShieldLevel() < 0.4)
            up = HSII18nUtil.getHullModString("HSITurbulanceShieldDanger");
        MagicUI.drawHUDStatusBar(ship, shield.getShieldLevel(), null, null, 0f,
                HSII18nUtil.getHullModString("HSITurbulanceShield0"), up, false);
        MagicUI.drawInterfaceStatusBar(ship, shield.getShieldLevel(), null, null,
                shield.getExtra() / (shield.getExtra() + shield.getShieldCap()),
                HSII18nUtil.getHullModString("HSITurbulanceShield0"),
                (int) (shield.getCurrent() + shield.getExtra()));
    }
}
