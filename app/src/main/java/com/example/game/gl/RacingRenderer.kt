package com.example.game.gl

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.CarBodyType
import com.example.game.CarCustomization
import com.example.game.GameEngine
import com.example.game.GameScreen
import com.example.game.LiveryStyle
import com.example.game.PaintFinish
import com.example.game.SpoilerStyle
import com.example.game.physics.VehicleState
import com.example.game.world.RoadType
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.sin

class RacingRenderer(private val engine: GameEngine) : GLSurfaceView.Renderer {
    private lateinit var skyShader: ShaderProgram
    private lateinit var worldShader: ShaderProgram
    private lateinit var carShader: ShaderProgram
    private lateinit var fxShader: ShaderProgram
    private lateinit var meshes: MeshBundle
    private lateinit var textures: TextureBundle

    private val viewMat = FloatArray(16)
    private val projMat = FloatArray(16)
    private val viewProjMat = FloatArray(16)
    private val modelMat = FloatArray(16)
    private val wheelMat = FloatArray(16)
    private val scratchMatA = FloatArray(16)
    private val scratchMatB = FloatArray(16)
    private val skyView = FloatArray(16)
    private val skyVp = FloatArray(16)
    private val normalMat = FloatArray(9)

    private val sunDir = floatArrayOf(-0.62f, 0.34f, -0.71f)
    private val fogColor = floatArrayOf(0.86f, 0.64f, 0.38f)
    private val fogDensity = 0.0033f

    private var aspect = 1.78f
    private var lastTimeNs = 0L

    private val policeConfig = CarCustomization(
        bodyType = CarBodyType.COUPE_GTR,
        paintIndex = 4,
        accentIndex = 3,
        paintFinish = PaintFinish.METALLIC,
        livery = LiveryStyle.APEX_PRO,
        spoiler = SpoilerStyle.LIP,
        rimColorIndex = 1
    )

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glClearColor(fogColor[0], fogColor[1], fogColor[2], 1f)

        skyShader = ShaderProgram(Shaders.SKY_VERT, Shaders.SKY_FRAG)
        worldShader = ShaderProgram(Shaders.WORLD_VERT, Shaders.WORLD_FRAG)
        carShader = ShaderProgram(Shaders.CAR_VERT, Shaders.CAR_FRAG)
        fxShader = ShaderProgram(Shaders.FX_VERT, Shaders.FX_FRAG)
        meshes = MeshBundle()
        textures = TextureBundle()
        lastTimeNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        aspect = if (height > 0) width.toFloat() / height.toFloat() else 1.78f
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastTimeNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastTimeNs = now

        engine.update(dt)

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        Matrix.perspectiveM(projMat, 0, engine.camFov, aspect, 0.3f, 820f)
        Matrix.setLookAtM(
            viewMat, 0,
            engine.camX, engine.camY, engine.camZ,
            engine.camLookX, engine.camLookY, engine.camLookZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(viewProjMat, 0, projMat, 0, viewMat, 0)

        drawSky()
        drawWorld()
        drawGroundDecals()

        if (engine.screen == GameScreen.GARAGE) {
            drawGarageCarAndTurntable()
        } else {
            drawCar(engine.player, engine.carConfig, isPolice = false, drawNos = engine.player.isNosActive)
            for (p in engine.police) {
                if (p.active) drawCar(p.state, policeConfig, isPolice = true, drawNos = p.state.isNosActive)
            }
            for (rv in engine.rivals) {
                drawCar(rv.state, rv.config, isPolice = false, drawNos = rv.state.isNosActive)
            }
            for (t in engine.traffic) {
                drawTrafficCar(t.state, t.r, t.g, t.b)
            }
        }

        drawInteractiveGates()
        drawParticles()
    }

    private fun drawSky() {
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        System.arraycopy(viewMat, 0, skyView, 0, 16)
        skyView[12] = 0f; skyView[13] = 0f; skyView[14] = 0f
        Matrix.multiplyMM(skyVp, 0, projMat, 0, skyView, 0)

        skyShader.use()
        GLES30.glUniformMatrix4fv(skyShader.loc("uViewProj"), 1, false, skyVp, 0)
        GLES30.glUniform3f(skyShader.loc("uSunDir"), sunDir[0], sunDir[1], sunDir[2])
        meshes.skyCube.draw()
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(true)
    }

    private fun drawWorld() {
        worldShader.use()
        GLES30.glUniformMatrix4fv(worldShader.loc("uViewProj"), 1, false, viewProjMat, 0)
        GLES30.glUniform3f(worldShader.loc("uSunDir"), sunDir[0], sunDir[1], sunDir[2])
        GLES30.glUniform3f(worldShader.loc("uCamPos"), engine.camX, engine.camY, engine.camZ)
        GLES30.glUniform3f(worldShader.loc("uFogColor"), fogColor[0], fogColor[1], fogColor[2])
        GLES30.glUniform1f(worldShader.loc("uFogDensity"), fogDensity)
        GLES30.glUniform1f(worldShader.loc("uEmissive"), 0f)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glUniform1i(worldShader.loc("uTex"), 0)

        // Base autumn valley ground plane
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.grass)
        GLES30.glUniform3f(worldShader.loc("uTint"), 1f, 0.96f, 0.88f)
        GLES30.glUniform2f(worldShader.loc("uUvScale"), 75f, 75f)
        GLES30.glUniform1f(worldShader.loc("uSpecStrength"), 0.05f)
        GLES30.glUniform1f(worldShader.loc("uSpecPower"), 12f)
        setModelIdentityScale(0f, -0.04f, 0f, 1080f, 1f, 1080f)
        uploadWorldModel()
        meshes.unitQuad.draw()

        // Industrial Drift Plaza asphalt slab
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.asphalt)
        GLES30.glUniform3f(worldShader.loc("uTint"), 0.95f, 0.92f, 0.88f)
        GLES30.glUniform2f(worldShader.loc("uUvScale"), 14f, 14f)
        GLES30.glUniform1f(worldShader.loc("uSpecStrength"), 0.30f)
        GLES30.glUniform1f(worldShader.loc("uSpecPower"), 28f)
        setModelIdentityScale(225f, 0.01f, 225f, 118f, 1f, 118f)
        uploadWorldModel()
        meshes.unitQuad.draw()

        // Distinct road types: Expressway, Cobblestone Old Town, Industrial Concrete, Autumn Dirt Trails!
        for (road in engine.world.roads) {
            val (tex, specStr, specPow, tileLen) = when (road.type) {
                RoadType.EXPRESSWAY -> QuadRoadStyle(textures.asphaltRoad, 0.42f, 40f, 26f)
                RoadType.COBBLE -> QuadRoadStyle(textures.roadCobble, 0.24f, 22f, 16f)
                RoadType.INDUSTRIAL -> QuadRoadStyle(textures.roadIndustrial, 0.20f, 18f, 18f)
                RoadType.DIRT -> QuadRoadStyle(textures.roadDirt, 0.06f, 10f, 16f)
            }
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex)
            GLES30.glUniform3f(worldShader.loc("uTint"), 1f, 0.97f, 0.94f)
            GLES30.glUniform1f(worldShader.loc("uSpecStrength"), specStr)
            GLES30.glUniform1f(worldShader.loc("uSpecPower"), specPow)
            GLES30.glUniform2f(worldShader.loc("uUvScale"), 1f, road.length / tileLen)

            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, road.x, road.yOffset, road.z)
            Matrix.rotateM(modelMat, 0, road.yawDeg, 0f, 1f, 0f)
            Matrix.scaleM(modelMat, 0, road.width, 1f, road.length)
            uploadWorldModel()
            meshes.unitQuad.draw()
        }

        // City buildings, apex curbs & harbor water
        GLES30.glUniform2f(worldShader.loc("uUvScale"), 1f, 1f)
        for (b in engine.world.buildings) {
            when (b.style) {
                0 -> {
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.buildingGlass)
                    GLES30.glUniform1f(worldShader.loc("uSpecStrength"), 0.35f)
                    GLES30.glUniform1f(worldShader.loc("uSpecPower"), 42f)
                }
                1 -> {
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.buildingBrick)
                    GLES30.glUniform1f(worldShader.loc("uSpecStrength"), 0.14f)
                    GLES30.glUniform1f(worldShader.loc("uSpecPower"), 18f)
                }
                2 -> {
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.buildingIndustrial)
                    GLES30.glUniform1f(worldShader.loc("uSpecStrength"), 0.22f)
                    GLES30.glUniform1f(worldShader.loc("uSpecPower"), 24f)
                }
                4 -> {
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.curbRedWhite)
                    GLES30.glUniform1f(worldShader.loc("uSpecStrength"), 0.10f)
                    GLES30.glUniform1f(worldShader.loc("uSpecPower"), 14f)
                }
                5 -> {
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.water)
                    GLES30.glUniform1f(worldShader.loc("uSpecStrength"), 0.92f)
                    GLES30.glUniform1f(worldShader.loc("uSpecPower"), 84f)
                }
                else -> {
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.concrete)
                    GLES30.glUniform1f(worldShader.loc("uSpecStrength"), 0.12f)
                    GLES30.glUniform1f(worldShader.loc("uSpecPower"), 16f)
                }
            }
            GLES30.glUniform3f(worldShader.loc("uTint"), b.tintR, b.tintG, b.tintB)
            setModelIdentityScale(b.x, 0f, b.z, b.w, b.h, b.d)
            uploadWorldModel()
            meshes.unitBoxTile.draw()
        }

        // Stunt jump ramps
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.concrete)
        GLES30.glUniform3f(worldShader.loc("uTint"), 1.0f, 0.72f, 0.24f)
        for (r in engine.world.ramps) {
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, r.x, 0f, r.z)
            val rotY = if (r.alongX) (if (r.dirSign > 0f) 90f else -90f) else (if (r.dirSign > 0f) 0f else 180f)
            Matrix.rotateM(modelMat, 0, rotY, 0f, 1f, 0f)
            Matrix.scaleM(modelMat, 0, r.width, r.height, r.length)
            uploadWorldModel()
            meshes.rampMesh.draw()
        }

        // World props: autumn trees, lampposts, industrial silos, overhead highway gantries
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.white)
        GLES30.glUniform1f(worldShader.loc("uSpecStrength"), 0.10f)
        for (prop in engine.world.props) {
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, prop.x, 0f, prop.z)
            when (prop.type) {
                0 -> {
                    Matrix.scaleM(modelMat, 0, prop.scale, prop.scale, prop.scale)
                    uploadWorldModel()
                    GLES30.glUniform3f(worldShader.loc("uTint"), 0.30f, 0.22f, 0.16f)
                    meshes.treeTrunk.draw()
                    GLES30.glUniform3f(worldShader.loc("uTint"), prop.tintR, prop.tintG, prop.tintB)
                    meshes.treeCanopy.draw()
                }
                1 -> {
                    Matrix.rotateM(modelMat, 0, prop.yaw, 0f, 1f, 0f)
                    uploadWorldModel()
                    GLES30.glUniform3f(worldShader.loc("uTint"), 0.26f, 0.25f, 0.24f)
                    meshes.lampPost.draw()
                }
                2 -> {
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.concrete)
                    Matrix.scaleM(modelMat, 0, prop.scale * 0.7f, prop.scale, prop.scale * 0.7f)
                    uploadWorldModel()
                    GLES30.glUniform3f(worldShader.loc("uTint"), prop.tintR, prop.tintG, prop.tintB)
                    meshes.silo.draw()
                    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.white)
                }
                3 -> {
                    // Overhead steel highway gantry bridge with colored route signboard
                    Matrix.rotateM(modelMat, 0, prop.yaw, 0f, 1f, 0f)
                    // Left leg
                    Matrix.translateM(scratchMatA, 0, modelMat, 0, -15.5f, 0f, 0f)
                    Matrix.scaleM(scratchMatA, 0, 0.9f, 9.2f, 0.9f)
                    uploadWorldMat(scratchMatA)
                    GLES30.glUniform3f(worldShader.loc("uTint"), 0.36f, 0.36f, 0.38f)
                    meshes.unitBox.draw()
                    // Right leg
                    Matrix.translateM(scratchMatA, 0, modelMat, 0, 15.5f, 0f, 0f)
                    Matrix.scaleM(scratchMatA, 0, 0.9f, 9.2f, 0.9f)
                    uploadWorldMat(scratchMatA)
                    meshes.unitBox.draw()
                    // Steel cross truss
                    Matrix.translateM(scratchMatA, 0, modelMat, 0, 0f, 8.6f, 0f)
                    Matrix.scaleM(scratchMatA, 0, 32.0f, 0.8f, 0.8f)
                    uploadWorldMat(scratchMatA)
                    meshes.unitBox.draw()
                    // Highway signboard
                    Matrix.translateM(scratchMatA, 0, modelMat, 0, 0f, 7.6f, 0.45f)
                    Matrix.scaleM(scratchMatA, 0, 18.0f, 2.8f, 0.35f)
                    uploadWorldMat(scratchMatA)
                    GLES30.glUniform3f(worldShader.loc("uTint"), prop.tintR, prop.tintG, prop.tintB)
                    meshes.unitBox.draw()
                }
            }
        }
    }

    private data class QuadRoadStyle(val tex: Int, val spec: Float, val pow: Float, val tileLen: Float)

    private fun drawGarageCarAndTurntable() {
        val gx = engine.world.garagePosX
        val gz = engine.world.garagePosZ

        worldShader.use()
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.asphalt)
        GLES30.glUniform3f(worldShader.loc("uTint"), 0.45f, 0.36f, 0.28f)
        GLES30.glUniform2f(worldShader.loc("uUvScale"), 2f, 2f)
        GLES30.glUniform1f(worldShader.loc("uSpecStrength"), 0.85f)
        GLES30.glUniform1f(worldShader.loc("uSpecPower"), 64f)
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, gx, 0.04f, gz)
        Matrix.scaleM(modelMat, 0, 6.4f, 0.14f, 6.4f)
        uploadWorldModel()
        meshes.silo.draw()

        val showcaseState = VehicleState(x = gx, y = 0.18f, z = gz, yaw = 0f)
        drawCar(showcaseState, engine.carConfig, isPolice = false, drawNos = false)
    }

    private fun drawCar(state: VehicleState, config: CarCustomization, isPolice: Boolean, drawNos: Boolean) {
        val pack = meshes.cars[config.bodyType] ?: return
        val bodySpec = config.bodyType

        carShader.use()
        GLES30.glUniformMatrix4fv(carShader.loc("uViewProj"), 1, false, viewProjMat, 0)
        GLES30.glUniform3f(carShader.loc("uSunDir"), sunDir[0], sunDir[1], sunDir[2])
        GLES30.glUniform3f(carShader.loc("uCamPos"), engine.camX, engine.camY, engine.camZ)
        GLES30.glUniform3f(carShader.loc("uFogColor"), fogColor[0], fogColor[1], fogColor[2])
        GLES30.glUniform1f(carShader.loc("uFogDensity"), fogDensity)
        GLES30.glUniform1f(carShader.loc("uAlpha"), 1f)

        // Pivot roll/pitch cleanly around the chassis center of mass (+0.58m) so flipping looks natural!
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, state.x, state.y + 0.58f, state.z)
        Matrix.rotateM(modelMat, 0, state.yaw * (180f / PI.toFloat()), 0f, 1f, 0f)
        Matrix.rotateM(modelMat, 0, state.bodyPitch * (180f / PI.toFloat()), 1f, 0f, 0f)
        Matrix.rotateM(modelMat, 0, state.bodyRoll * (180f / PI.toFloat()), 0f, 0f, 1f)
        Matrix.translateM(modelMat, 0, 0f, -0.58f, 0f)
        uploadCarModel()

        val paint = config.bodyPaint
        val accent = config.accentPaint
        GLES30.glUniform3f(carShader.loc("uBaseColor"), paint.r, paint.g, paint.b)
        GLES30.glUniform3f(carShader.loc("uAccentColor"), accent.r, accent.g, accent.b)
        GLES30.glUniform1f(carShader.loc("uMetallic"), config.paintFinish.metallic)
        GLES30.glUniform1f(carShader.loc("uRoughness"), config.paintFinish.roughness)
        GLES30.glUniform1i(carShader.loc("uLiveryMode"), config.livery.ordinal)
        GLES30.glUniform1f(carShader.loc("uEmissive"), 0f)
        pack.body.draw()

        if (config.spoiler != SpoilerStyle.NONE) {
            val spMesh = meshes.spoilers[config.spoiler]
            if (spMesh != null) {
                Matrix.setIdentityM(scratchMatA, 0)
                val deckY = if (config.bodyType == CarBodyType.APEX_HYPER) 0.77f else 0.84f
                val deckZ = -bodySpec.length * 0.44f
                Matrix.translateM(scratchMatA, 0, modelMat, 0, 0f, deckY, deckZ)
                uploadMatrix(scratchMatA)
                GLES30.glUniform1i(carShader.loc("uLiveryMode"), 0)
                GLES30.glUniform3f(carShader.loc("uBaseColor"), 0.11f, 0.11f, 0.13f)
                GLES30.glUniform1f(carShader.loc("uMetallic"), 0.55f)
                GLES30.glUniform1f(carShader.loc("uRoughness"), 0.25f)
                spMesh.draw()
                uploadCarModel()
            }
        }

        val tintVal = when (config.tintLevel) {
            0 -> 0.22f
            1 -> 0.10f
            else -> 0.04f
        }
        GLES30.glUniform1i(carShader.loc("uLiveryMode"), 0)
        GLES30.glUniform3f(carShader.loc("uBaseColor"), tintVal, tintVal + 0.03f, tintVal + 0.06f)
        GLES30.glUniform1f(carShader.loc("uMetallic"), 0.90f)
        GLES30.glUniform1f(carShader.loc("uRoughness"), 0.08f)
        pack.glass.draw()

        GLES30.glUniform3f(carShader.loc("uBaseColor"), 0.09f, 0.09f, 0.10f)
        GLES30.glUniform1f(carShader.loc("uMetallic"), 0.20f)
        GLES30.glUniform1f(carShader.loc("uRoughness"), 0.55f)
        pack.trim.draw()

        GLES30.glUniform1f(carShader.loc("uEmissive"), 1.6f)
        GLES30.glUniform3f(carShader.loc("uEmissiveColor"), 1.0f, 0.96f, 0.85f)
        pack.headlights.draw()

        val brakeGlow = if (state.isBraking) 2.2f else 1.05f
        GLES30.glUniform1f(carShader.loc("uEmissive"), brakeGlow)
        GLES30.glUniform3f(carShader.loc("uEmissiveColor"), 1.0f, 0.10f, 0.08f)
        pack.taillights.draw()

        if (isPolice) {
            Matrix.translateM(scratchMatA, 0, modelMat, 0, 0f, 1.28f, -0.18f)
            uploadMatrix(scratchMatA)
            GLES30.glUniform1f(carShader.loc("uEmissive"), 0f)
            GLES30.glUniform3f(carShader.loc("uBaseColor"), 0.08f, 0.08f, 0.09f)
            meshes.lightbarBase.draw()

            val flash = (sin(engine.sirenFlashTime * 16f) > 0f)
            Matrix.translateM(scratchMatB, 0, scratchMatA, 0, -0.32f, 0f, 0f)
            uploadMatrix(scratchMatB)
            GLES30.glUniform1f(carShader.loc("uEmissive"), if (flash) 2.8f else 0.7f)
            GLES30.glUniform3f(carShader.loc("uEmissiveColor"), 1.0f, 0.08f, 0.12f)
            meshes.lightbarHalf.draw()

            Matrix.translateM(scratchMatB, 0, scratchMatA, 0, 0.32f, 0f, 0f)
            uploadMatrix(scratchMatB)
            GLES30.glUniform1f(carShader.loc("uEmissive"), if (!flash) 2.8f else 0.7f)
            GLES30.glUniform3f(carShader.loc("uEmissiveColor"), 0.10f, 0.45f, 1.0f)
            meshes.lightbarHalf.draw()
        }

        if (drawNos) {
            val flicker = 0.85f + sin(engine.sirenFlashTime * 55f) * 0.25f
            for (ex in floatArrayOf(-0.54f, 0.54f)) {
                Matrix.translateM(scratchMatA, 0, modelMat, 0, ex, 0.28f, -bodySpec.length * 0.51f)
                Matrix.scaleM(scratchMatA, 0, 0.9f, 0.9f, flicker)
                uploadMatrix(scratchMatA)
                GLES30.glUniform1f(carShader.loc("uEmissive"), 2.4f)
                GLES30.glUniform3f(carShader.loc("uEmissiveColor"), 0.25f, 0.86f, 1.0f)
                meshes.nosFlame.draw()
            }
        }

        // Wheels attach directly to chassis transform so they flip together with the car!
        val rimMesh = meshes.rims[config.rimStyle] ?: meshes.rims.values.first()
        val rimCol = config.rimPaint
        val calCol = config.caliperPaint
        val halfTrack = bodySpec.width * 0.485f
        val frontZ = bodySpec.wheelbase * 0.5f
        val rearZ = -bodySpec.wheelbase * 0.5f
        val wheelY = bodySpec.wheelRadius

        val wheels = arrayOf(
            Triple(-halfTrack, frontZ, true),
            Triple(halfTrack, frontZ, true),
            Triple(-halfTrack, rearZ, false),
            Triple(halfTrack, rearZ, false)
        )
        GLES30.glUniform1f(carShader.loc("uEmissive"), 0f)
        for ((wx, wz, isFront) in wheels) {
            Matrix.translateM(wheelMat, 0, modelMat, 0, wx, wheelY, wz)
            if (isFront) {
                Matrix.rotateM(wheelMat, 0, state.steerAngle * (180f / PI.toFloat()), 0f, 1f, 0f)
            }
            uploadMatrix(wheelMat)
            GLES30.glUniform3f(carShader.loc("uBaseColor"), calCol.r, calCol.g, calCol.b)
            GLES30.glUniform1f(carShader.loc("uMetallic"), 0.65f)
            GLES30.glUniform1f(carShader.loc("uRoughness"), 0.22f)
            meshes.caliper.draw()

            Matrix.rotateM(wheelMat, 0, state.wheelSpin * (180f / PI.toFloat()), 1f, 0f, 0f)
            uploadMatrix(wheelMat)

            GLES30.glUniform3f(carShader.loc("uBaseColor"), 0.11f, 0.11f, 0.12f)
            GLES30.glUniform1f(carShader.loc("uMetallic"), 0.05f)
            GLES30.glUniform1f(carShader.loc("uRoughness"), 0.78f)
            meshes.tire.draw()

            GLES30.glUniform3f(carShader.loc("uBaseColor"), 0.64f, 0.64f, 0.66f)
            GLES30.glUniform1f(carShader.loc("uMetallic"), 0.90f)
            GLES30.glUniform1f(carShader.loc("uRoughness"), 0.18f)
            meshes.brakeDisc.draw()

            GLES30.glUniform3f(carShader.loc("uBaseColor"), rimCol.r, rimCol.g, rimCol.b)
            GLES30.glUniform1f(carShader.loc("uMetallic"), 0.85f)
            GLES30.glUniform1f(carShader.loc("uRoughness"), 0.16f)
            rimMesh.draw()
        }
    }

    private fun drawTrafficCar(state: VehicleState, r: Float, g: Float, b: Float) {
        carShader.use()
        GLES30.glUniformMatrix4fv(carShader.loc("uViewProj"), 1, false, viewProjMat, 0)
        GLES30.glUniform3f(carShader.loc("uSunDir"), sunDir[0], sunDir[1], sunDir[2])
        GLES30.glUniform3f(carShader.loc("uCamPos"), engine.camX, engine.camY, engine.camZ)
        GLES30.glUniform3f(carShader.loc("uFogColor"), fogColor[0], fogColor[1], fogColor[2])
        GLES30.glUniform1f(carShader.loc("uFogDensity"), fogDensity)
        GLES30.glUniform1f(carShader.loc("uAlpha"), 1f)
        GLES30.glUniform1i(carShader.loc("uLiveryMode"), 0)
        GLES30.glUniform1f(carShader.loc("uEmissive"), 0f)

        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, state.x, state.y + 0.58f, state.z)
        Matrix.rotateM(modelMat, 0, state.yaw * (180f / PI.toFloat()), 0f, 1f, 0f)
        Matrix.rotateM(modelMat, 0, state.bodyPitch * (180f / PI.toFloat()), 1f, 0f, 0f)
        Matrix.rotateM(modelMat, 0, state.bodyRoll * (180f / PI.toFloat()), 0f, 0f, 1f)
        Matrix.translateM(modelMat, 0, 0f, -0.58f, 0f)
        Matrix.scaleM(modelMat, 0, 0.95f, 1.05f, 0.92f)
        uploadCarModel()

        val pack = meshes.cars[CarBodyType.COUPE_GTR] ?: return
        GLES30.glUniform3f(carShader.loc("uBaseColor"), r, g, b)
        GLES30.glUniform1f(carShader.loc("uMetallic"), 0.45f)
        GLES30.glUniform1f(carShader.loc("uRoughness"), 0.32f)
        pack.body.draw()

        GLES30.glUniform3f(carShader.loc("uBaseColor"), 0.08f, 0.10f, 0.12f)
        pack.glass.draw()
        pack.trim.draw()

        GLES30.glUniform1f(carShader.loc("uEmissive"), 1.2f)
        GLES30.glUniform3f(carShader.loc("uEmissiveColor"), 1f, 0.92f, 0.72f)
        pack.headlights.draw()
        GLES30.glUniform3f(carShader.loc("uEmissiveColor"), 0.95f, 0.12f, 0.08f)
        pack.taillights.draw()
    }

    private fun drawGroundDecals() {
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)

        fxShader.use()
        GLES30.glUniformMatrix4fv(fxShader.loc("uViewProj"), 1, false, viewProjMat, 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glUniform1i(fxShader.loc("uTex"), 0)

        GLES30.glUniform1f(fxShader.loc("uUseTex"), 0f)
        for (s in engine.skidMarks) {
            if (!s.active) continue
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, s.x, 0.048f, s.z)
            Matrix.rotateM(modelMat, 0, s.yaw * (180f / PI.toFloat()), 0f, 1f, 0f)
            Matrix.scaleM(modelMat, 0, 0.34f, 1f, 1.35f)
            GLES30.glUniformMatrix4fv(fxShader.loc("uModel"), 1, false, modelMat, 0)
            GLES30.glUniform4f(fxShader.loc("uColor"), 0.05f, 0.05f, 0.05f, s.alpha)
            meshes.unitQuad.draw()
        }

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.softBlob)
        GLES30.glUniform1f(fxShader.loc("uUseTex"), 1f)

        val shadowY = if (engine.screen == GameScreen.GARAGE) 0.13f else 0.06f
        val sx = if (engine.screen == GameScreen.GARAGE) engine.world.garagePosX else engine.player.x
        val sz = if (engine.screen == GameScreen.GARAGE) engine.world.garagePosZ else engine.player.z
        val syaw = if (engine.screen == GameScreen.GARAGE) 0f else engine.player.yaw

        drawSoftDecal(sx, shadowY, sz, syaw, 3.3f, 6.0f, 0f, 0f, 0f, 0.62f)
        if (engine.carConfig.neonIndex > 0) {
            val n = engine.carConfig.neonPaint
            drawSoftDecal(sx, shadowY + 0.01f, sz, syaw, 3.8f, 6.4f, n.r, n.g, n.b, 0.58f)
        }
        if (engine.screen != GameScreen.GARAGE) {
            for (p in engine.police) {
                if (p.active) drawSoftDecal(p.state.x, 0.06f, p.state.z, p.state.yaw, 3.2f, 5.8f, 0f, 0f, 0f, 0.55f)
            }
            for (rv in engine.rivals) {
                drawSoftDecal(rv.state.x, 0.06f, rv.state.z, rv.state.yaw, 3.2f, 5.8f, 0f, 0f, 0f, 0.55f)
            }
            for (t in engine.traffic) {
                drawSoftDecal(t.state.x, 0.06f, t.state.z, t.state.yaw, 3.0f, 5.2f, 0f, 0f, 0f, 0.45f)
            }
        }

        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun drawSoftDecal(
        x: Float, y: Float, z: Float, yaw: Float,
        w: Float, l: Float, r: Float, g: Float, b: Float, a: Float
    ) {
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, x, y, z)
        Matrix.rotateM(modelMat, 0, yaw * (180f / PI.toFloat()), 0f, 1f, 0f)
        Matrix.scaleM(modelMat, 0, w, 1f, l)
        GLES30.glUniformMatrix4fv(fxShader.loc("uModel"), 1, false, modelMat, 0)
        GLES30.glUniform4f(fxShader.loc("uColor"), r, g, b, a)
        meshes.unitQuad.draw()
    }

    private fun drawInteractiveGates() {
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        GLES30.glDepthMask(false)
        fxShader.use()
        GLES30.glUniformMatrix4fv(fxShader.loc("uViewProj"), 1, false, viewProjMat, 0)
        GLES30.glUniform1f(fxShader.loc("uUseTex"), 0f)

        val pulse = 0.55f + 0.25f * sin(engine.sirenFlashTime * 4f)
        for (trap in engine.world.speedTraps) {
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, trap.x, 0f, trap.z)
            if (trap.alongX) Matrix.rotateM(modelMat, 0, 90f, 0f, 1f, 0f)
            Matrix.translateM(scratchMatA, 0, modelMat, 0, -11.5f, 0f, 0f)
            Matrix.scaleM(scratchMatA, 0, 0.8f, 11f, 0.8f)
            GLES30.glUniformMatrix4fv(fxShader.loc("uModel"), 1, false, scratchMatA, 0)
            GLES30.glUniform4f(fxShader.loc("uColor"), 1.0f, 0.65f, 0.14f, pulse)
            meshes.unitBox.draw()

            Matrix.translateM(scratchMatA, 0, modelMat, 0, 11.5f, 0f, 0f)
            Matrix.scaleM(scratchMatA, 0, 0.8f, 11f, 0.8f)
            GLES30.glUniformMatrix4fv(fxShader.loc("uModel"), 1, false, scratchMatA, 0)
            meshes.unitBox.draw()

            Matrix.translateM(scratchMatA, 0, modelMat, 0, 0f, 10.4f, 0f)
            Matrix.scaleM(scratchMatA, 0, 23.8f, 1.1f, 0.8f)
            GLES30.glUniformMatrix4fv(fxShader.loc("uModel"), 1, false, scratchMatA, 0)
            GLES30.glUniform4f(fxShader.loc("uColor"), 1.0f, 0.78f, 0.25f, pulse * 0.9f)
            meshes.unitBox.draw()
        }

        if (engine.raceActive) {
            val cp = engine.world.raceCheckpoints[engine.raceCheckpointIdx]
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, cp.x, 0f, cp.z)
            Matrix.rotateM(modelMat, 0, engine.sirenFlashTime * 60f, 0f, 1f, 0f)
            Matrix.scaleM(modelMat, 0, 12f, 45f, 12f)
            GLES30.glUniformMatrix4fv(fxShader.loc("uModel"), 1, false, modelMat, 0)
            GLES30.glUniform4f(fxShader.loc("uColor"), 0.20f, 0.88f, 1.0f, 0.28f)
            meshes.silo.draw()
        }

        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun drawParticles() {
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        fxShader.use()
        GLES30.glUniformMatrix4fv(fxShader.loc("uViewProj"), 1, false, viewProjMat, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.softBlob)
        GLES30.glUniform1f(fxShader.loc("uUseTex"), 1f)

        for (p in engine.particles) {
            if (!p.active) continue
            val t = (p.life / p.maxLife).coerceIn(0f, 1f)
            val alpha = p.a * (1f - t)
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, p.x, p.y, p.z)
            Matrix.scaleM(modelMat, 0, p.size, p.size, p.size)
            GLES30.glUniformMatrix4fv(fxShader.loc("uModel"), 1, false, modelMat, 0)
            GLES30.glUniform4f(fxShader.loc("uColor"), p.r, p.g, p.b, alpha)
            meshes.unitBox.draw()
        }

        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun setModelIdentityScale(tx: Float, ty: Float, tz: Float, sx: Float, sy: Float, sz: Float) {
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, tx, ty, tz)
        Matrix.scaleM(modelMat, 0, sx, sy, sz)
    }

    private fun uploadWorldModel() = uploadWorldMat(modelMat)

    private fun uploadWorldMat(m: FloatArray) {
        GLES30.glUniformMatrix4fv(worldShader.loc("uModel"), 1, false, m, 0)
        computeNormalMat(m)
        GLES30.glUniformMatrix3fv(worldShader.loc("uNormalMat"), 1, false, normalMat, 0)
    }

    private fun uploadCarModel() = uploadMatrix(modelMat)

    private fun uploadMatrix(m: FloatArray) {
        GLES30.glUniformMatrix4fv(carShader.loc("uModel"), 1, false, m, 0)
        computeNormalMat(m)
        GLES30.glUniformMatrix3fv(carShader.loc("uNormalMat"), 1, false, normalMat, 0)
    }

    private fun computeNormalMat(m: FloatArray) {
        normalMat[0] = m[0]; normalMat[1] = m[1]; normalMat[2] = m[2]
        normalMat[3] = m[4]; normalMat[4] = m[5]; normalMat[5] = m[6]
        normalMat[6] = m[8]; normalMat[7] = m[9]; normalMat[8] = m[10]
    }
}
