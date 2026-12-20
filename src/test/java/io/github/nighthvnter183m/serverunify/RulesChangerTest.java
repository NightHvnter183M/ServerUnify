package io.github.nighthvnter183m.serverunify;

import arc.Core;
import arc.files.Fi;
import arc.struct.Seq;
import io.github.nighthvnter183m.serverunify.units.RulesChanger;
import mindustry.Vars;
import mindustry.core.ContentLoader;
import mindustry.entities.bullet.BasicBulletType;
import mindustry.entities.bullet.LaserBulletType;
import mindustry.gen.Groups;
import mindustry.type.UnitType;
import mindustry.type.Weapon;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class RulesChangerTest {
    @TempDir
    Path tempDir;

    private ContentLoader contentLoader;
    private RulesChanger rulesChanger;
    private UnitType dagger;

    @BeforeEach
    void setup() {
        rulesChanger = new RulesChanger();
        Groups.init();

        Vars.mods = mock(mindustry.mod.Mods.class);
        Core.app = mock(arc.Application.class);
        doAnswer(inv -> {
            ((Runnable) inv.getArgument(0)).run();
            return null;
        }).when(Core.app).post(any(Runnable.class));

        contentLoader = spy(ContentLoader.class);
        Vars.content = contentLoader;

        dagger = spy(new UnitType("dagger"));
        doNothing().when(dagger).init();
        dagger.health = 150f;
        dagger.armor = 2f;
        dagger.speed = 0.5f;
        dagger.range = 100f;
        dagger.maxRange = 100f;

        BasicBulletType bullet = new BasicBulletType();
        bullet.damage = 10f;
        bullet.lifetime = 50f;

        LaserBulletType frag = new LaserBulletType();
        frag.damage = 20f;
        frag.length = 80f;
        bullet.fragBullet = frag;

        Weapon weapon = new Weapon("test-weapon");
        weapon.bullet = bullet;
        dagger.weapons = Seq.with(weapon);

        when(contentLoader.units()).thenReturn(Seq.with(dagger));
        when(contentLoader.unit("dagger")).thenReturn(dagger);
    }

    @Test
    void createConfigWhenMissing() {
        Fi folder = new Fi(tempDir.toFile());
        rulesChanger.init(folder);
        assertTrue(rulesChanger.configOk);
        assertTrue(rulesChanger.configCreated);
        assertEquals(1, rulesChanger.totalUnits());
        assertTrue(folder.child("ServerUnify-Units.json").exists());
    }

    @Test
    void appliesChangesAndIsIdempotentOnReload() {
        Fi folder = new Fi(tempDir.toFile());
        folder.child("ServerUnify-Units.json").writeString("""
        {
            "dagger": {
            "name": "dagger",
            "isModified": true,
            "health": 300,
            "defenceValue": 5,
            "speed": 1.0,
            "damageMultiplier": 2.0,
            "rangeMultiplier": 1.5
            }
        }
        """);
        rulesChanger.init(folder);
        //imitating use of /reconfigurations
        rulesChanger.init(folder);
        assertEquals(1, rulesChanger.applied);
        assertEquals(0, rulesChanger.skipped);
        assertEquals(300f, dagger.health);
        assertEquals(5f, dagger.armor);
        assertEquals(150f, dagger.range);
        BasicBulletType bullet = (BasicBulletType) dagger.weapons.first().bullet;
        LaserBulletType frag = (LaserBulletType) bullet.fragBullet;
        assertEquals(20f, bullet.damage);
        assertEquals(75f, bullet.lifetime);
        assertEquals(40f, frag.damage);
        assertEquals(120f, frag.length);
    }

    @Test
    void regeneratesOriginalStatsAndRecoversFromNull() {
        Fi folder = new Fi(tempDir.toFile());
        Fi file = folder.child("ServerUnify-Units.json");
        file.writeString("""
                {"dagger":{"isModified":true,"health":300,"defenceValue":2,"speed":1,
                "damageMultiplier":2,"rangeMultiplier":1}}
                """);
        rulesChanger.init(folder);
        assertEquals(300f, dagger.health);
        file.delete();
        rulesChanger.init(folder);
        assertEquals(150f, dagger.health);
        String valid = file.readString();
        file.writeString("null");
        rulesChanger.init(folder);
        assertFalse(rulesChanger.configOk);
        file.writeString(valid);
        rulesChanger.init(folder);
        assertTrue(rulesChanger.configOk);
        assertEquals(1, rulesChanger.totalUnits());
    }

    @Test
    void skipInvalidStats() {
        Fi folder = new Fi(tempDir.toFile());
        folder.child("ServerUnify-Units.json").writeString("""
            {
              "dagger": {
                "name": "dagger",
                "isModified": true,
                "health": -10,
                "defenceValue": 2,
                "speed": 1.0,
                "damageMultiplier": 1.0,
                "rangeMultiplier": 1.0
              }
            }
            """);
        rulesChanger.init(folder);
        assertEquals(0, rulesChanger.applied);
        assertEquals(1, rulesChanger.skipped);
        assertEquals(150f, dagger.health);

    }
}
