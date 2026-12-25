#define _GNU_SOURCE

#include <errno.h>
#include <fcntl.h>
#include <grp.h>
#include <linux/if.h>
#include <linux/if_tun.h>
#include <pwd.h>
#include <stddef.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/socket.h>
#include <sys/un.h>
#include <time.h>
#include <unistd.h>

static void fail(const char *what) {
    fprintf(stderr, "csqtt-tunfd: %s: %s\n", what, strerror(errno));
    exit(1);
}

int main(int argc, char **argv) {
    const char *ifname = argc > 1 ? argv[1] : "csqtt_tun";
    const char *socket_name = argc > 2 ? argv[2] : "csqtt-tun";
    const char *run_user = argc > 3 ? argv[3] : NULL;
    if (strlen(ifname) >= IFNAMSIZ || strlen(socket_name) + 1 >= sizeof(((struct sockaddr_un *)0)->sun_path)) {
        fprintf(stderr, "csqtt-tunfd: invalid interface or socket name\n");
        return 2;
    }

    int tun = open("/dev/net/tun", O_RDWR | O_NONBLOCK | O_CLOEXEC);
    if (tun < 0) fail("open /dev/net/tun");
    struct ifreq request;
    memset(&request, 0, sizeof(request));
    request.ifr_flags = IFF_TUN | IFF_NO_PI;
    memcpy(request.ifr_name, ifname, strlen(ifname));
    if (ioctl(tun, TUNSETIFF, &request) < 0) fail("TUNSETIFF");

    if (run_user) {
        struct passwd *pw = getpwnam(run_user);
        if (!pw) fail("getpwnam");
        if (initgroups(pw->pw_name, pw->pw_gid) < 0) fail("initgroups");
        if (setgid(pw->pw_gid) < 0) fail("setgid");
        if (setuid(pw->pw_uid) < 0) fail("setuid");
    }

    int sock = socket(AF_UNIX, SOCK_STREAM | SOCK_CLOEXEC, 0);
    if (sock < 0) fail("socket");
    struct sockaddr_un address;
    memset(&address, 0, sizeof(address));
    address.sun_family = AF_UNIX;
    memcpy(address.sun_path + 1, socket_name, strlen(socket_name));
    socklen_t length = (socklen_t)(offsetof(struct sockaddr_un, sun_path) + 1 + strlen(socket_name));
    for (int attempt = 0; connect(sock, (struct sockaddr *)&address, length) < 0; attempt++) {
        if (attempt >= 100) fail("connect abstract socket");
        struct timespec delay = { .tv_sec = 0, .tv_nsec = 100000000 };
        nanosleep(&delay, NULL);
    }

    if (run_user) {
        struct ucred peer;
        socklen_t peer_len = sizeof(peer);
        if (getsockopt(sock, SOL_SOCKET, SO_PEERCRED, &peer, &peer_len) < 0)
            fail("getsockopt SO_PEERCRED");
        if (peer.uid != getuid()) {
            fprintf(stderr, "csqtt-tunfd: unexpected socket owner\n");
            return 1;
        }
    }

    char payload = 1;
    struct iovec vector = { .iov_base = &payload, .iov_len = 1 };
    char control[CMSG_SPACE(sizeof(int))];
    memset(control, 0, sizeof(control));
    struct msghdr message;
    memset(&message, 0, sizeof(message));
    message.msg_iov = &vector;
    message.msg_iovlen = 1;
    message.msg_control = control;
    message.msg_controllen = sizeof(control);
    struct cmsghdr *header = CMSG_FIRSTHDR(&message);
    header->cmsg_level = SOL_SOCKET;
    header->cmsg_type = SCM_RIGHTS;
    header->cmsg_len = CMSG_LEN(sizeof(int));
    memcpy(CMSG_DATA(header), &tun, sizeof(tun));
    if (sendmsg(sock, &message, MSG_NOSIGNAL) < 0) fail("sendmsg SCM_RIGHTS");

    char acknowledgement = 0;
    if (read(sock, &acknowledgement, 1) != 1 || acknowledgement != 1) {
        fprintf(stderr, "csqtt-tunfd: client did not accept TUN descriptor\n");
        return 1;
    }
    close(sock);
    close(tun);
    return 0;
}
