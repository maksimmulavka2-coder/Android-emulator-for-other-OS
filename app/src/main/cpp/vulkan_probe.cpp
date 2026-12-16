#include <jni.h>
#include <vulkan/vulkan.h>
#include <sstream>
#include <vector>
#include <string>
#include <algorithm>

static bool hasExt(const std::vector<VkExtensionProperties>& exts, const char* name) {
    return std::any_of(exts.begin(), exts.end(), [name](const VkExtensionProperties& e) {
        return std::string(e.extensionName) == name;
    });
}
static std::string vkVersion(uint32_t v) {
    std::ostringstream s;
    s << VK_API_VERSION_MAJOR(v) << "." << VK_API_VERSION_MINOR(v) << "." << VK_API_VERSION_PATCH(v);
    return s.str();
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_homelvm_MainActivity_nativeGetVulkanInfo(JNIEnv* env, jobject) {
    std::ostringstream out;
    VkApplicationInfo app{};
    app.sType = VK_STRUCTURE_TYPE_APPLICATION_INFO;
    app.pApplicationName = "HOMELVM GPU Probe";
    app.apiVersion = VK_API_VERSION_1_1;

    VkInstanceCreateInfo ci{};
    ci.sType = VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO;
    ci.pApplicationInfo = &app;
    VkInstance instance = VK_NULL_HANDLE;
    VkResult res = vkCreateInstance(&ci, nullptr, &instance);
    if (res != VK_SUCCESS) {
        app.apiVersion = VK_API_VERSION_1_0;
        res = vkCreateInstance(&ci, nullptr, &instance);
    }
    if (res != VK_SUCCESS || instance == VK_NULL_HANDLE) {
        out << "Vulkan unavailable. VkResult: " << res
            << "\nAndroid system GPU driver remains unchanged.";
        return env->NewStringUTF(out.str().c_str());
    }

    uint32_t count = 0;
    res = vkEnumeratePhysicalDevices(instance, &count, nullptr);
    if (res != VK_SUCCESS || count == 0) {
        out << "Vulkan loader found, but no physical GPU was enumerated. VkResult: " << res;
        vkDestroyInstance(instance, nullptr);
        return env->NewStringUTF(out.str().c_str());
    }
    std::vector<VkPhysicalDevice> devices(count);
    vkEnumeratePhysicalDevices(instance, &count, devices.data());
    out << "Vulkan loader: AVAILABLE\nPhysical devices: " << count;

    for (uint32_t i = 0; i < count; ++i) {
        VkPhysicalDeviceProperties p{};
        vkGetPhysicalDeviceProperties(devices[i], &p);
        uint32_t n = 0;
        vkEnumerateDeviceExtensionProperties(devices[i], nullptr, &n, nullptr);
        std::vector<VkExtensionProperties> exts(n);
        if (n) vkEnumerateDeviceExtensionProperties(devices[i], nullptr, &n, exts.data());

        bool api11 = VK_API_VERSION_MAJOR(p.apiVersion) > 1 ||
            (VK_API_VERSION_MAJOR(p.apiVersion) == 1 && VK_API_VERSION_MINOR(p.apiVersion) >= 1);
        bool dma = hasExt(exts, "VK_EXT_external_memory_dma_buf");
        bool drm = hasExt(exts, "VK_EXT_image_drm_format_modifier");
        bool foreign = hasExt(exts, "VK_EXT_queue_family_foreign");
        bool fd = hasExt(exts, "VK_KHR_external_memory_fd");

        out << "\n\nGPU " << (i + 1) << ": " << p.deviceName
            << "\nVendor ID: 0x" << std::hex << p.vendorID
            << "  Device ID: 0x" << p.deviceID << std::dec
            << "\nDriver version: " << p.driverVersion
            << "\nVulkan API: " << vkVersion(p.apiVersion)
            << "\nVulkan 1.1+: " << (api11 ? "YES" : "NO")
            << "\nExternal memory DMA-BUF: " << (dma ? "YES" : "NO")
            << "\nDRM format modifier: " << (drm ? "YES" : "NO")
            << "\nForeign queue family: " << (foreign ? "YES" : "NO")
            << "\nExternal memory FD: " << (fd ? "YES" : "NO")
            << "\nVenus preliminary extension check: " << (api11 && dma && drm && foreign ? "PASS" : "NOT MET");
    }
    out << "\n\nThese are preliminary host checks only, not a Venus certification. "
        << "Guest GPU acceleration is not active in this build.";
    vkDestroyInstance(instance, nullptr);
    return env->NewStringUTF(out.str().c_str());
}
