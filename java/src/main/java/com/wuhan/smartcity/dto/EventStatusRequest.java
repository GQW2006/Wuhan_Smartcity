package com.wuhan.smartcity.dto;

/** PUT /api/Wuhan_events/{id}/status 请求体 */
public class EventStatusRequest {

    private String status;

    public String getStatus(){
         return status; 
        }
    public void setStatus(String status) {
         this.status = status;
         }
}

