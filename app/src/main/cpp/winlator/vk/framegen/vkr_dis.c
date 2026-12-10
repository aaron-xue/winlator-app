#include "vkr_dis.h"

VkrDis* vkr_dis_create(VkDevice device, VkPhysicalDevice physical_device) {
    (void)device;
    (void)physical_device;
    return NULL;
}

void vkr_dis_destroy(VkrDis* dis) {
    (void)dis;
}

void vkr_dis_configure(VkrDis* dis, uint32_t flow_min_side, uint32_t target_fps,
                       float refresh_rate) {
    (void)dis;
    (void)flow_min_side;
    (void)target_fps;
    (void)refresh_rate;
}

void vkr_dis_set_debug_flow(VkrDis* dis, bool debug_flow) {
    (void)dis;
    (void)debug_flow;
}

bool vkr_dis_needs_rebuild(const VkrDis* dis, uint32_t width, uint32_t height,
                           VkFormat format, VkrDisContentRect content) {
    (void)dis;
    (void)width;
    (void)height;
    (void)format;
    (void)content;
    return false;
}

bool vkr_dis_prepare(VkrDis* dis, uint32_t width, uint32_t height, VkFormat format,
                     VkrDisContentRect content) {
    (void)dis;
    (void)width;
    (void)height;
    (void)format;
    (void)content;
    return false;
}

uint32_t vkr_dis_plan(VkrDis* dis, uint32_t capacity, uint64_t source_frames) {
    (void)dis;
    (void)capacity;
    (void)source_frames;
    return 0;
}

void vkr_dis_process(VkrDis* dis, VkCommandBuffer cmd, VkImage source,
                     uint32_t width, uint32_t height, uint32_t generations) {
    (void)dis;
    (void)cmd;
    (void)source;
    (void)width;
    (void)height;
    (void)generations;
}

void vkr_dis_generate_into(VkrDis* dis, VkCommandBuffer cmd, uint32_t generation,
                           uint32_t target_index, VkImage target_image,
                           VkImageView target_view, uint32_t width, uint32_t height,
                           VkImage base_image) {
    (void)dis;
    (void)cmd;
    (void)generation;
    (void)target_index;
    (void)target_image;
    (void)target_view;
    (void)width;
    (void)height;
    (void)base_image;
}

void vkr_dis_debug_into(VkrDis* dis, VkCommandBuffer cmd, VkImage target_image,
                        uint32_t width, uint32_t height) {
    (void)dis;
    (void)cmd;
    (void)target_image;
    (void)width;
    (void)height;
}

void vkr_dis_forget_targets(VkrDis* dis) {
    (void)dis;
}

void vkr_dis_reset(VkrDis* dis) {
    (void)dis;
}