package org.springframework.samples.petclinic.owner;

import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.samples.petclinic.security.AccessPolicy;
import org.springframework.samples.petclinic.system.BusinessException;
import org.springframework.web.multipart.MultipartFile;

@Service
public class PetAvatarService {

	private final JdbcTemplate jdbc;

	private final AccessPolicy access;

	public PetAvatarService(JdbcTemplate jdbc, AccessPolicy access) {
		this.jdbc = jdbc;
		this.access = access;
	}

	public byte[] read(Integer id) {
		access.pet(id);
		return jdbc.query("select content from pet_avatars where pet_id=?", (r, n) -> r.getBytes(1), id)
			.stream()
			.findFirst()
			.orElse(null);
	}

	@org.springframework.transaction.annotation.Transactional
	public void upload(Integer id, MultipartFile file) {
		access.ownPet(id);
		if (jdbc.queryForObject("select count(*) from pet_details where pet_id=? and retired=true", Integer.class,
				id) > 0)
			throw new BusinessException("petx.retired");
		if (file == null || file.isEmpty() || file.getSize() > 2 * 1024 * 1024)
			throw new BusinessException("portal.avatarInvalid");
		try (var input = file.getInputStream(); var stream = javax.imageio.ImageIO.createImageInputStream(input)) {
			var readers = javax.imageio.ImageIO.getImageReaders(stream);
			if (!readers.hasNext())
				throw new BusinessException("portal.avatarInvalid");
			var reader = readers.next();
			try {
				String format = reader.getFormatName().toLowerCase(java.util.Locale.ROOT);
				if (!java.util.List.of("png", "jpeg", "jpg").contains(format))
					throw new BusinessException("portal.avatarInvalid");
				reader.setInput(stream);
				if (reader.getWidth(0) > 2048 || reader.getHeight(0) > 2048)
					throw new BusinessException("portal.avatarInvalid");
				var image = reader.read(0);
				if (image.getWidth() > 512 || image.getHeight() > 512) {
					double ratio = 512.0 / Math.max(image.getWidth(), image.getHeight());
					var thumbnail = new java.awt.image.BufferedImage(Math.max(1, (int) (image.getWidth() * ratio)),
							Math.max(1, (int) (image.getHeight() * ratio)), java.awt.image.BufferedImage.TYPE_INT_ARGB);
					var graphics = thumbnail.createGraphics();
					graphics.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
							java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
					graphics.drawImage(image, 0, 0, thumbnail.getWidth(), thumbnail.getHeight(), null);
					graphics.dispose();
					image = thumbnail;
				}
				var bytes = new java.io.ByteArrayOutputStream();
				javax.imageio.ImageIO.write(image, "png", bytes);
				jdbc.update("delete from pet_avatars where pet_id=?", id);
				jdbc.update("insert into pet_avatars(pet_id,content) values(?,?)", id, bytes.toByteArray());
			}
			finally {
				reader.dispose();
			}
		}
		catch (java.io.IOException ex) {
			throw new BusinessException("portal.avatarInvalid");
		}
	}

}
