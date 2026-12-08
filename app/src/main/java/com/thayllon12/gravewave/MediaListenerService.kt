package com.thayllon12.gravewave

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.media.session.MediaSessionManager
import android.content.Context
import android.content.ComponentName

class MediaListenerService:NotificationListenerService(){
 override fun onListenerConnected(){super.onListenerConnected();refresh()}
 override fun onNotificationPosted(sbn:StatusBarNotification?){refresh()}
 override fun onNotificationRemoved(sbn:StatusBarNotification?){refresh()}
 private fun refresh(){
  try{
   val manager=getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
   manager.getActiveSessions(ComponentName(this,MediaListenerService::class.java))
  }catch(_:SecurityException){}catch(_:Exception){}
 }
}