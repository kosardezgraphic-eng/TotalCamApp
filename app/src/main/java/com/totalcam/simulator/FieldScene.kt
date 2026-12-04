package com.totalcam.simulator

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class FieldScene(context:Context):GLSurfaceView(context){ init { setEGLContextClientVersion(2); setRenderer(SceneRenderer()); renderMode=RENDERMODE_CONTINUOUSLY } }
private class SceneRenderer:GLSurfaceView.Renderer {
 private val vs="attribute vec4 p; void main(){gl_Position=p; gl_PointSize=8.0;}"
 private val fs="precision mediump float; uniform vec4 c; void main(){gl_FragColor=c;}"
 private var program=0
 private val data=floatArrayOf(-.85f,-.65f,0f,.85f,-.65f,0f,.85f,.65f,0f,-.85f,.65f,0f,-.55f,-.4f,0f,-.3f,-.1f,0f,-.05f,.2f,0f,.2f,.45f,0f,0f,-.1f,0f,0f,.6f,0f,-.12f,.4f,0f,.12f,.4f,0f,.5f,.3f,0f,.5f,.7f,0f,.72f,.7f,0f,.72f,.3f,0f)
 private lateinit var buf:FloatBuffer
 override fun onSurfaceCreated(gl:GL10?,cfg:EGLConfig?){ GLES20.glClearColor(.055f,.09f,.13f,1f); val a=GLES20.glCreateShader( GLES20.GL_VERTEX_SHADER).also{GLES20.glShaderSource(it,vs);GLES20.glCompileShader(it)}; val b=GLES20.glCreateShader(GLES20.GL_FRAGMENT_SHADER).also{GLES20.glShaderSource(it,fs);GLES20.glCompileShader(it)}; program=GLES20.glCreateProgram().also{GLES20.glAttachShader(it,a);GLES20.glAttachShader(it,b);GLES20.glLinkProgram(it)}; buf=ByteBuffer.allocateDirect(data.size*4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(data).also{it.position(0)} }
 override fun onSurfaceChanged(gl:GL10?,w:Int,h:Int){GLES20.glViewport(0,0,w,h)}
 override fun onDrawFrame(gl:GL10?){GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);GLES20.glUseProgram(program);val p=GLES20.glGetAttribLocation(program,"p");val c=GLES20.glGetUniformLocation(program,"c");GLES20.glEnableVertexAttribArray(p);GLES20.glVertexAttribPointer(p,3,GLES20.GL_FLOAT,false,0,buf);GLES20.glUniform4f(c,.2f,.65f,.7f,1f);GLES20.glDrawArrays(GLES20.GL_LINE_LOOP,0,4);GLES20.glUniform4f(c,.9f,.65f,.25f,1f);GLES20.glDrawArrays(GLES20.GL_LINES,8,2);GLES20.glUniform4f(c,.85f,.35f,.25f,1f);GLES20.glDrawArrays(GLES20.GL_LINE_LOOP,10,4);GLES20.glDisableVertexAttribArray(p)}
}
