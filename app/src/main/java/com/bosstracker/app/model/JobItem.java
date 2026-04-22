package com.bosstracker.app.model;

public class JobItem {
    private String companyName;
    private String companyAddress;
    private String jobTitle;
    private String publishTime;
    private String city;
    private String detailUrl;

    public JobItem() {}

    public JobItem(String companyName, String companyAddress, String jobTitle,
                   String publishTime, String city, String detailUrl) {
        this.companyName = companyName;
        this.companyAddress = companyAddress;
        this.jobTitle = jobTitle;
        this.publishTime = publishTime;
        this.city = city;
        this.detailUrl = detailUrl;
    }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }

    public String getCompanyAddress() { return companyAddress; }
    public void setCompanyAddress(String companyAddress) { this.companyAddress = companyAddress; }

    public String getJobTitle() { return jobTitle; }
    public void setJobTitle(String jobTitle) { this.jobTitle = jobTitle; }

    public String getPublishTime() { return publishTime; }
    public void setPublishTime(String publishTime) { this.publishTime = publishTime; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getDetailUrl() { return detailUrl; }
    public void setDetailUrl(String detailUrl) { this.detailUrl = detailUrl; }
}
